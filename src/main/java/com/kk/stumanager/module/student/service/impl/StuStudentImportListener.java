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
 *
 * 你的任务：按 TODO-1~7 补全（完整答案：教程文档第 10 课第 7 步）。
 * 顺序提示：先写 invoke（TODO-1~4），它依赖 fail()（TODO-5）；最后写 doAfterAllAnalysed 和 getResult。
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
        // TODO-1 计算 Excel 实际行号并计数：
        //        int excelRowNum = context.readRowHolder().getRowIndex() + 2;   ← 数据行下标从 0 数、表头占第 1 行
        //        result.setTotal(result.getTotal() + 1);

        // TODO-2 手动基础校验（重点知识三：@Valid 只在 Controller 边界生效，这里必须手验）：
        //        学号 null 或 isBlank() → fail(excelRowNum, row, "学号不能为空"); return;
        //        姓名 null 或 isBlank() → fail(excelRowNum, row, "姓名不能为空"); return;
        //        班级编码 null 或 isBlank() → fail(excelRowNum, row, "班级编码不能为空"); return;
        //        （记住：校验失败后必须 return，不能继续往下走）

        // TODO-3 行模型 → 业务 DTO（trim 去掉手滑空格；性别/年份/电话允许为空）：
        //        StuStudentCreate dto = new StuStudentCreate();
        //        dto.setStudentNo(row.getStudentNo().trim());
        //        dto.setName(row.getName().trim());
        //        dto.setGender(row.getGender());
        //        dto.setClassCode(row.getClassCode().trim());   ← 编码交给 Service 解析成班级 id
        //        dto.setEnrollYear(row.getEnrollYear());
        //        dto.setPhone(row.getPhone());

        // TODO-4 逐行建档（重点知识二：逐行容错）：
        //        try {
        //            stuStudentService.create(dto);              ← create 自带 @Transactional，一行一个事务
        //            result.setSuccess(result.getSuccess() + 1);
        //        } catch (BusinessException e) {
        //            fail(excelRowNum, row, e.getMessage());     ← e.getMessage() 就是业务话术，直接进错误明细
        //        }
    }

    // TODO-5: 记一行失败：
    //        private void fail(int rowNum, StuStudentImport row, String reason) {
    //            result.setFail(result.getFail() + 1);          ← 失败数 +1
    //            result.addError(rowNum, row.getStudentNo(), reason);   ← 明细 +1 条
    //        }

    /** 全部行读完后回调（EasyExcel 的 ReadListener 接口要求必须实现；收尾逻辑写在这里） */
    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        // TODO-6: log.info("导入完成：共 {} 行，成功 {} 行，失败 {} 行", result.getTotal(), result.getSuccess(), result.getFail());
    }

    // TODO-7: 给 Service 取结果用：
    //        public StuStudentImportResult getResult() {
    //            return result;
    //        }
}
