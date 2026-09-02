package com.kk.stumanager.module.student.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.module.student.dto.StuStudentCreate;
import com.kk.stumanager.module.student.dto.StuStudentImport;
import com.kk.stumanager.module.student.dto.StuStudentImportResult;
import com.kk.stumanager.module.student.service.StuStudentService;
import lombok.extern.slf4j.Slf4j;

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
 */
@Slf4j
public class StuStudentImportListener extends AnalysisEventListener<StuStudentImport> {

    private final StuStudentService stuStudentService;   // 逐行建档（持有的是代理对象，事务生效）
    private final StuStudentImportResult result = new StuStudentImportResult();   // 本次导入的结果集

    public StuStudentImportListener(StuStudentService stuStudentService) {
        this.stuStudentService = stuStudentService;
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

        // ② 行模型 → 业务 DTO（trim 去掉用户 Excel 里手滑打的空格；性别/年份/电话允许为空）
        StuStudentCreate dto = new StuStudentCreate();
        dto.setStudentNo(row.getStudentNo().trim());
        dto.setName(row.getName().trim());
        dto.setGender(row.getGender());
        dto.setClassCode(row.getClassCode().trim());   // 编码交给 Service 解析成班级 id
        dto.setEnrollYear(row.getEnrollYear());
        dto.setPhone(row.getPhone());

        // ③ 逐行建档：成功 +1；失败【catch 住】记入明细，绝不让一行拖垮整批。
        //    create() 自带 @Transactional → 这一行要么全部成功提交、要么全部回滚
        try {
            stuStudentService.create(dto);
            result.setSuccess(result.getSuccess() + 1);
        } catch (BusinessException e) {
            // e.getMessage() 就是业务校验的话术（"学号已存在"、"班级不存在"…），直接进错误明细
            fail(excelRowNum, row, e.getMessage());
        }
    }

    /** 记一行失败：失败数 +1，错误明细 +1 条 */
    private void fail(int rowNum, StuStudentImport row, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, row.getStudentNo(), reason);
    }

    /** 全部行读完后回调：收尾逻辑写这里（比如发站内信通知导入完成——后续课的作业） */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("导入完成：共 {} 行，成功 {} 行，失败 {} 行", result.getTotal(), result.getSuccess(), result.getFail());
    }

    /** 给 Service 取结果用 */
    public StuStudentImportResult getResult() {
        return result;
    }
}
