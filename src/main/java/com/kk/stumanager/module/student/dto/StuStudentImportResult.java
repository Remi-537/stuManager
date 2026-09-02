package com.kk.stumanager.module.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 导入结果：前端拿到后展示「成功 N 行、失败 M 行 + 逐行失败原因」。
 *
 * 设计要点：失败绝不让整个导入中断——把每行错误收集起来一次返回，
 * 管理员照着错误明细改 Excel，改完重导即可。
 */
@Data
public class StuStudentImportResult {

    private int total;      // 数据总行数（不含表头）
    private int success;    // 成功建档数（dry-run 模式下 = 校验通过行数）
    private int fail;       // 失败行数

    /** 失败明细列表（每个元素 = Excel 的一行错误）；先 new 好，外部直接 add，不怕空指针 */
    private List<ImportError> errors = new ArrayList<>();

    /** 工具方法：记一行错误。把「组装明细对象」的动作收在结果类里，调用方一行搞定 */
    public void addError(int rowNum, String studentNo, String reason) {
        ImportError e = new ImportError();
        e.setRowNum(rowNum);
        e.setStudentNo(studentNo);
        e.setReason(reason);
        this.errors.add(e);
    }

    /**
     * 一行导入错误。
     *
     * ① static 内部类知识点：不持有外部类实例的引用，可以独立 new；
     * ② @ExcelProperty 是写方向表头（第 10.5 课）：dry-run 校验后把 errors 直接
     *    EasyExcel.write 成「错误报告.xlsx」，每行 = 行号/学号/失败原因；
     * ③ 普通可变 bean（非 final）：EasyExcel 写方向读 getter 即可，但保持 bean 规范最稳。
     */
    @Data
    public static class ImportError {
        @ExcelProperty("行号")
        private int rowNum;        // 出错的是 Excel 第几行（表头算第 1 行，数据从第 2 行起）

        @ExcelProperty("学号")
        private String studentNo;  // 该行学号（学号本身错了就原样返回，方便用户定位）

        @ExcelProperty("失败原因")
        private String reason;     // 失败原因（业务校验抛出的 message）
    }
}
