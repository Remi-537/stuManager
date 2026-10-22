package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduClassImport;
import com.kk.stumanager.modules.student.dto.EduClassImportResult;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.EduClassService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * 班级导入监听器（照抄 StuStudentImportListener，第 10 课作业 4）。
 *
 * 与学生的差异：
 * ① 必填项 5 个：班级编码/班级名称/年级/学院编码/专业编码；
 * ② dry-run 校验要解析两个编码 + 一致性（专业必须属于所选学院）；
 * ③ 正式模式把两个【编码】交给 Service 解析（EduClassServiceImpl.create 的编码解析段）。
 */
@Slf4j
public class EduClassImportListener extends AnalysisEventListener<EduClassImport> {

    private final EduClassService eduClassService;       // 逐行建档（持有的是代理对象，事务生效）
    private final EduClassMapper eduClassMapper;         // dry-run 班级编码查重（整改 #12）
    private final EduCollegeMapper eduCollegeMapper;     // dry-run 校验学院编码
    private final EduMajorMapper eduMajorMapper;         // dry-run 校验专业编码 + 一致性
    private final boolean dryRun;                        // true = 只校验不建档
    private final Set<String> seenClassCodes = new HashSet<>();   // 文件内班级编码去重
    /**
     * -- GETTER --
     * 给 Service 取结果用
     */
    @Getter
    private final EduClassImportResult result = new EduClassImportResult();

    public EduClassImportListener(EduClassService eduClassService, EduClassMapper eduClassMapper,
                                  EduCollegeMapper eduCollegeMapper, EduMajorMapper eduMajorMapper, boolean dryRun) {
        this.eduClassService = eduClassService;
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.dryRun = dryRun;
    }

    /** EasyExcel 每读到一个数据行调用一次 */
    @Override
    public void invoke(EduClassImport row, AnalysisContext context) {
        // Excel 实际行号 = 数据行下标 + 2（表头占第 1 行、下标从 0 数），错误明细里用给人看的行号
        int excelRowNum = context.readRowHolder().getRowIndex() + 2;
        result.setTotal(result.getTotal() + 1);   // 来一行计一行

        // ① 手动基础校验（5 个必填）：导入不经过 Controller，DTO 的 @NotBlank 不生效，必须自己补
        if (row.getClassCode() == null || row.getClassCode().isBlank()) {
            fail(excelRowNum, row, "班级编码不能为空");
            return;
        }
        if (row.getClassName() == null || row.getClassName().isBlank()) {
            fail(excelRowNum, row, "班级名称不能为空");
            return;
        }
        if (row.getGrade() == null || row.getGrade().isBlank()) {
            fail(excelRowNum, row, "年级不能为空");
            return;
        }
        if (row.getCollegeCode() == null || row.getCollegeCode().isBlank()) {
            fail(excelRowNum, row, "学院编码不能为空");
            return;
        }
        if (row.getMajorCode() == null || row.getMajorCode().isBlank()) {
            fail(excelRowNum, row, "专业编码不能为空");
            return;
        }

        // ② 文件内去重：同一班级编码只处理第一行（幂等第一道闸）
        String code = row.getClassCode().trim();
        if (!seenClassCodes.add(code)) {
            fail(excelRowNum, row, "文件内班级编码重复: " + code);
            return;
        }

        // ③ dry-run 校验模式：解析两个编码 + 一致性校验，不建档
        if (dryRun) {
            EduCollege college = eduCollegeMapper.findActiveByCode(row.getCollegeCode().trim());
            if (college == null || college.getDeleted() == 1) {
                fail(excelRowNum, row, "学院不存在: " + row.getCollegeCode().trim());
                return;
            }
            EduMajor major = eduMajorMapper.findActiveByCode(row.getMajorCode().trim());
            if (major == null || major.getDeleted() == 1) {
                fail(excelRowNum, row, "专业不存在: " + row.getMajorCode().trim());
                return;
            }
            // 班级编码查重（整改 #12：dry-run 与正式导入同一套规则——已存在的编码必须出现在校验报告里）
            var conflict = eduClassMapper.findActiveByCode(code);
            if (conflict != null) {
                fail(excelRowNum, row, "编码 " + code + " 已被班级「" + conflict.getClassName()
                        + "」(id=" + conflict.getId() + ")占用，请更换编码");
                return;
            }
            // ★一致性：专业必须属于所选学院（Long 比较值必须用 equals，不能用 ==）
            if (!major.getCollegeId().equals(college.getId())) {
                fail(excelRowNum, row, "所选专业不属于该学院");
                return;
            }
            result.setSuccess(result.getSuccess() + 1);   // 校验通过行数
            return;
        }

        // ④ 正式模式：两个【编码】交给 Service 解析成 id，逐行建档、逐行容错
        EduClassCreate dto = new EduClassCreate();
        dto.setClassCode(code);
        dto.setClassName(row.getClassName().trim());
        dto.setGrade(row.getGrade().trim());
        dto.setCollegeCode(row.getCollegeCode().trim());
        dto.setMajorCode(row.getMajorCode().trim());
        try {
            eduClassService.create(dto);   // create 自带 @Transactional → 一行一个事务
            result.setSuccess(result.getSuccess() + 1);
        } catch (BusinessException e) {
            fail(excelRowNum, row, e.getMessage());   // 业务话术直接进错误明细
        }
    }

    /** 记一行失败：失败数 +1，错误明细 +1 条 */
    private void fail(int rowNum, EduClassImport row, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, row.getClassCode(), reason);
    }

    /** 全部行读完后回调（ReadListener 接口要求必须实现） */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("班级导入完成：共 {} 行，成功 {} 行，失败 {} 行", result.getTotal(), result.getSuccess(), result.getFail());
    }

}
