package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentImport;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * 导入监听器（第 10 课 ★核心文件）：EasyExcel 每读到一行数据就回调一次 {@link #invoke}。
 *
 * 生命周期（EasyExcel 与你的代码的交互方式，理解它才能调试导入问题）：
 *   开始 → invokeHeadMap（读表头，本课不用）
 *        → invoke（每行一次：总数 5000 行就回调 5000 次）
 *        → doAfterAllAnalysed（全部读完，收尾）
 *        → 若 Excel 解析出致命异常 → onException
 *
 * 为什么用「普通类 + new」，而不是 @Component 交给 Spring 管理？
 *   ① 每次导入都要一个【全新的结果集】（result 不能跨导入复用），new 出来最干净；
 *   ② 事务照样生效——它持有的 stuStudentService 引用是从 ServiceImpl 传来的【代理对象】，
 *      跨对象调用代理方法，@Transactional 正常拦截（同类自调用才会绕过代理）。
 *
 * 第 10.5 课增强：
 *   ① dryRun 校验模式：只体检不建档（导入前先跑一遍，把错误行回写成 Excel 报告）；
 *   ② 性别中文兼容："男/女/0/1/2" 翻译成编码；
 *   ③ 文件内重复学号去重：同一学号只处理第一行（幂等防重第一道闸）。
 */
@Slf4j
public class StuStudentImportListener extends AnalysisEventListener<StuStudentImport> {

    private final StuStudentService stuStudentService;   // 逐行建档（持有的是代理对象，事务生效）
    private final SysUserService sysUserService;         // dry-run 学号查重（整改 #12：跨模块走 Service 接口）
    private final EduClassMapper eduClassMapper;         // dry-run 校验班级编码用
    private final EduCollegeMapper eduCollegeMapper;     // 学院编码校验
    private final EduMajorMapper eduMajorMapper;         // 专业编码校验
    private final boolean dryRun;                        // true = 只校验不建档（导入前体检）
    private final Set<String> seenStudentNos = new HashSet<>();   // 文件内学号去重
    /**
     * -- GETTER --
     * 给 Service 取结果用
     */
    @Getter
    private final StuStudentImportResult result = new StuStudentImportResult();   // 本次导入的结果集

    public StuStudentImportListener(StuStudentService stuStudentService, SysUserService sysUserService,
                                    EduClassMapper eduClassMapper, EduCollegeMapper eduCollegeMapper,
                                    EduMajorMapper eduMajorMapper, boolean dryRun) {
        this.stuStudentService = stuStudentService;
        this.sysUserService = sysUserService;
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.dryRun = dryRun;
    }

    /** EasyExcel 每读到一个数据行调用一次（本课的"每行一个事务"就发生在这里面） */
    @Override
    public void invoke(StuStudentImport row, AnalysisContext context) {
        // Excel 实际行号 = 数据行下标 + 2（表头占第 1 行、下标从 0 数），错误明细里用给人看的行号
        int excelRowNum = context.readRowHolder().getRowIndex() + 2;
        result.setTotal(result.getTotal() + 1);   // 来一行计一行

        // ① 手动基础校验：导入不经过 Controller，DTO 的 @NotBlank 不会生效，
        //    这里必须自己补——学号/姓名/班级编码是建档的硬前提
        if (row.getStudentNo() == null || row.getStudentNo().isBlank()) {
            fail(excelRowNum, row, "学号不能为空");
            return;
        }
        if (row.getName() == null || row.getName().isBlank()) {
            fail(excelRowNum, row, "姓名不能为空");
            return;
        }
        if (row.getClassCode() == null || row.getClassCode().isBlank()) {
            fail(excelRowNum, row, "班级编码不能为空");
            return;
        }

        // ①.5 文件内去重（第 10.5 课）：同一学号出现多次只处理第一行，
        //      后续行报错——否则第二次 create 会撞唯一键，报"学号已存在"反而误导用户
        String no = row.getStudentNo().trim();
        if (!seenStudentNos.add(no)) {
            fail(excelRowNum, row, "文件内学号重复: " + no);
            return;
        }

        // ①.6 性别翻译（第 10.5 课）：支持 男/女/0/1/2；非法值拦下行
        Integer gender = translateGender(row.getGender());
        if (row.getGender() != null && !row.getGender().isBlank() && gender == null) {
            fail(excelRowNum, row, "性别只能填 男/女/0/1/2");
            return;
        }

        // ①.7 学籍状态翻译（第 30 课补齐模板列）：支持 在读/休学/退学/毕业/入伍保留学籍 或 0~4
        Integer status = translateStatus(row.getStatusText());
        if (row.getStatusText() != null && !row.getStatusText().isBlank() && status == null) {
            fail(excelRowNum, row, "学籍状态只能填 在读/休学/退学/毕业/入伍保留学籍 或 0~4");
            return;
        }

        // ② 班级/学院/专业三级校验（正式与 dry-run 同一套规则）
        //    学院、专业编码是新增列，允许为空（兼容旧模板）；填了就必须与班级归属一致。
        try {
            validateHierarchy(row);
        } catch (BusinessException e) {
            fail(excelRowNum, row, e.getMessage());
            return;
        }

        // ③ dry-run 校验模式（第 10.5 课）：只体检不建档——
        //    班级/学院/专业能对上且未软删、学号未占用，就算通过；
        //    真正的建档交给正式导入
        if (dryRun) {
            // 学号查重（整改 #12：dry-run 与正式导入同一套规则——已存在的学号必须出现在校验报告里，
            // 否则"校验通过、导入失败"会让用户改两遍文件）
            try {
                sysUserService.assertIdentifiersAvailable(no, no);
            } catch (BusinessException e) {
                fail(excelRowNum, row, e.getMessage());
                return;
            }
            result.setSuccess(result.getSuccess() + 1);   // 校验通过行数
            return;
        }

        // ③ 行模型 → 业务 DTO（trim 去掉用户 Excel 里手滑打的空格；年份/电话允许为空）
        StuStudentCreate dto = new StuStudentCreate();
        dto.setStudentNo(no);
        dto.setName(row.getName().trim());
        dto.setGender(gender);
        dto.setClassCode(row.getClassCode().trim());   // 编码交给 Service 解析成班级 id
        dto.setEnrollYear(row.getEnrollYear());
        dto.setPhone(row.getPhone());
        // 第 30 课补齐的模板列
        dto.setIdCard(trimToNull(row.getIdCard()));
        dto.setNativePlace(trimToNull(row.getNativePlace()));
        dto.setDormBuilding(trimToNull(row.getDormBuilding()));
        dto.setDormRoom(trimToNull(row.getDormRoom()));
        dto.setStatus(status);

        // ④ 逐行建档：成功 +1；失败【catch 住】记入明细，绝不让一行拖垮整批。
        //    create() 自带 @Transactional → 这一行要么全部成功提交、要么全部回滚
        try {
            InitialCredentialVO credential = stuStudentService.createWithCredential(dto);
            result.setSuccess(result.getSuccess() + 1);
            result.addCredential(no, dto.getName(), credential.getInitialPassword());
        } catch (BusinessException e) {
            // e.getMessage() 就是业务校验的话术（"学号已存在"、"班级不存在"…），直接进错误明细
            fail(excelRowNum, row, e.getMessage());
        }
    }

    /**
     * 三级编码校验：班级必须存在；学院/专业编码填了就必须与班级归属一致。
     *
     * <p>学院/专业两列是后加的，允许为空以兼容旧模板；一旦填写，就不再允许“专业属于别的学院”
     * 或“班级属于别的专业”这类错行进入档案。</p>
     */
    private void validateHierarchy(StuStudentImport row) {
        String classCode = row.getClassCode().trim();
        EduClass clazz = eduClassMapper.findActiveByCode(classCode);
        if (clazz == null) {
            throw new BusinessException("班级不存在: " + classCode);
        }

        String collegeCode = trimToNull(row.getCollegeCode());
        String majorCode = trimToNull(row.getMajorCode());

        EduCollege college = null;
        if (collegeCode != null) {
            college = eduCollegeMapper.findActiveByCode(collegeCode);
            if (college == null) {
                throw new BusinessException("学院不存在: " + collegeCode);
            }
        }

        EduMajor major = null;
        if (majorCode != null) {
            major = eduMajorMapper.findActiveByCode(majorCode);
            if (major == null) {
                throw new BusinessException("专业不存在: " + majorCode);
            }
        }

        if (college != null && !college.getId().equals(clazz.getCollegeId())) {
            throw new BusinessException("班级 " + classCode + " 不属于学院 " + collegeCode);
        }
        if (major != null && !major.getId().equals(clazz.getMajorId())) {
            throw new BusinessException("班级 " + classCode + " 不属于专业 " + majorCode);
        }
        if (college != null && major != null && !major.getCollegeId().equals(college.getId())) {
            throw new BusinessException("专业 " + majorCode + " 不属于学院 " + collegeCode);
        }
    }

    /** 记一行失败：失败数 +1，错误明细 +1 条 */
    private void fail(int rowNum, StuStudentImport row, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, row.getStudentNo(), reason);
    }

    /** 性别文本 → 编码：男→1 女→2 0→0；null/空白 → null（可空）；非法值 → null（由调用方报错） */
    private static Integer translateGender(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if ("男".equals(s) || "1".equals(s)) return 1;
        if ("女".equals(s) || "2".equals(s)) return 2;
        if ("0".equals(s)) return 0;
        return null;
    }

    /** 学籍状态文本 → 编码：在读→0 休学→1 退学→2 毕业→3 入伍保留学籍→4；非法 → null（由调用方报错） */
    private static Integer translateStatus(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim()) {
            case "在读", "0" -> 0;
            case "休学", "1" -> 1;
            case "退学", "2" -> 2;
            case "毕业", "3" -> 3;
            case "入伍保留学籍", "4" -> 4;
            default -> null;
        };
    }

    /** 空白字符串归一成 null（避免把 "" 写进库，影响后续判空逻辑） */
    private static String trimToNull(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        return s.isEmpty() ? null : s;
    }

    /** 全部行读完后回调：收尾逻辑写这里（比如发站内信通知导入完成——后续课的作业） */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("导入完成：共 {} 行，成功 {} 行，失败 {} 行", result.getTotal(), result.getSuccess(), result.getFail());
    }

}
