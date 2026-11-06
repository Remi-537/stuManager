package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.modules.system.entity.SysUser;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.system.dto.TeacherCreate;
import com.kk.stumanager.modules.system.dto.TeacherImport;
import com.kk.stumanager.modules.system.dto.TeacherImportResult;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysTeacherService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * 教师导入监听器（照抄 EduClassImportListener 的骨架，）。
 *
 * 【为什么导入不经 Controller，所以 @NotBlank 全部失效】
 *   EasyExcel 只做"一行 → 一个对象"的装配，不触发 Bean Validation，
 *   因此必填、长度、格式这些规则必须在这里手动补一遍，且要与正式建档的规则同源。
 *
 * 【逐行容错】一行失败只记错误明细，不影响其他行；正式模式下每行 create() 自带事务（一行一提交）。
 */
@Slf4j
public class TeacherImportListener extends AnalysisEventListener<TeacherImport> {

    private final SysTeacherService sysTeacherService;   // 代理对象：逐行建档（@Transactional 生效）
    private final SysUserMapper sysUserMapper;           // dry-run 查重（与正式导入同一套规则）
    private final EduClassService eduClassService;       // 班级编码解析（可选绑定）
    private final boolean dryRun;                        // true = 只校验不落库
    private final Set<String> seenUserNos = new HashSet<>();   // 文件内工号去重
    private final Set<String> seenClassCodes = new HashSet<>(); // 文件内班级去重（一个班只能绑定一位辅导员）

    /**
     * -- GETTER --
     * 给 Service 取结果用
     */
    @Getter
    private final TeacherImportResult result = new TeacherImportResult();

    public TeacherImportListener(SysTeacherService sysTeacherService, SysUserMapper sysUserMapper,
                                 EduClassService eduClassService, boolean dryRun) {
        this.sysTeacherService = sysTeacherService;
        this.sysUserMapper = sysUserMapper;
        this.eduClassService = eduClassService;
        this.dryRun = dryRun;
    }

    /** EasyExcel 每读到一个数据行调用一次 */
    @Override
    public void invoke(TeacherImport row, AnalysisContext context) {
        // Excel 实际行号 = 数据行下标 + 1（表头占第 1 行、下标从 0 数，包含表头偏移）
        int excelRowNum = context.readRowHolder().getRowIndex() + 1;
        result.setTotal(result.getTotal() + 1);

        // ① 基础必填校验（导入不经 Controller，注解不生效，必须手补）
        String userNo = trim(row.getUserNo());
        String realName = trim(row.getRealName());
        if (userNo == null) {
            fail(excelRowNum, row.getUserNo(), "工号不能为空");
            return;
        }
        if (realName == null) {
            fail(excelRowNum, userNo, "姓名不能为空");
            return;
        }
        if (userNo.length() < 2 || userNo.length() > 50) {
            fail(excelRowNum, userNo, "工号长度需在 2~50 位之间");
            return;
        }

        // ② 文件内去重：同一工号只处理第一行（幂等第一道闸）
        if (!seenUserNos.add(userNo)) {
            fail(excelRowNum, userNo, "文件内工号重复: " + userNo);
            return;
        }

        // ③ 角色解析：接受编码或中文名（"辅导员/院长/学工书记"），失败即坏行
        String roleCode;
        try {
            roleCode = sysTeacherService.resolveTeacherRoleCode(row.getRoleText());
        } catch (BusinessException e) {
            fail(excelRowNum, userNo, e.getMessage());
            return;
        }

        // ④ 学院编码解析（可空：空 = 不分配学院；辅导员允许无学院）
        Long collegeId;
        try {
            collegeId = sysTeacherService.resolveCollegeIdByCode(row.getCollegeCode());
        } catch (BusinessException e) {
            fail(excelRowNum, userNo, e.getMessage());
            return;
        }
        if (collegeId == null && !"counselor".equals(roleCode)) {
            fail(excelRowNum, userNo, "院长/学工书记必须填写学院编码");
            return;
        }

        // ⑤ 班级编码解析（可选）：留空 = 不设置班级；填写则把该班辅导员绑定为这位教师
        Long classId = null;
        String classCode = trim(row.getClassCode());
        if (classCode != null) {
            if (!"counselor".equals(roleCode)) {
                fail(excelRowNum, userNo, "只有辅导员可以设置班级");
                return;
            }
            if (seenClassCodes.contains(classCode)) {
                fail(excelRowNum, userNo, "文件内班级重复: " + classCode);
                return;
            }
            EduClass targetClass = eduClassService.findActiveByCode(classCode);
            if (targetClass == null) {
                fail(excelRowNum, userNo, "班级不存在: " + classCode);
                return;
            }
            if (targetClass.getCounselorId() != null) {
                fail(excelRowNum, userNo, "班级已绑定辅导员，请先在班级管理中解除");
                return;
            }
            if (collegeId == null) {
                collegeId = targetClass.getCollegeId();
            } else if (!collegeId.equals(targetClass.getCollegeId())) {
                fail(excelRowNum, userNo, "班级不属于所选学院");
                return;
            }
            seenClassCodes.add(classCode);
            classId = targetClass.getId();
        }

        // ⑥ 账号查重（dry-run 与正式导入同一套规则：已存在的活跃工号必须出现在校验报告里；
        //    软删账号不占位，允许重新建档）
        SysUser owner = sysUserMapper.findIdentityOwner(userNo, userNo, null);
        if (owner != null) {
            fail(excelRowNum, userNo, "该工号已存在");
            return;
        }

        if (dryRun) {
            result.setSuccess(result.getSuccess() + 1);   // 校验通过行数
            return;
        }

        // ⑦ 正式模式：交给 Service 建档（一行一个事务），业务话术直接进错误明细
        TeacherCreate dto = new TeacherCreate();
        dto.setUserNo(userNo);
        dto.setRealName(realName);
        dto.setRoleCode(roleCode);
        dto.setCollegeId(collegeId);
        dto.setClassId(classId);
        dto.setPhone(trim(row.getPhone()));
        dto.setEmail(trim(row.getEmail()));
        dto.setStatus("停用".equals(trim(row.getStatusText())) ? 1 : 0);
        try {
            InitialCredentialVO credential = sysTeacherService.createWithCredential(dto);
            result.setSuccess(result.getSuccess() + 1);
            result.addCredential(userNo, realName, credential.getInitialPassword());
        } catch (BusinessException e) {
            fail(excelRowNum, userNo, e.getMessage());
        }
    }

    /** 记一行失败：失败数 +1，错误明细 +1 条 */
    private void fail(int rowNum, String userNo, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, userNo, reason);
    }

    /** 全部行读完后回调（ReadListener 接口要求必须实现） */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("教师导入完成：共 {} 行，成功 {} 行，失败 {} 行",
                result.getTotal(), result.getSuccess(), result.getFail());
    }

    private static String trim(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
