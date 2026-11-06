package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 班级导入结果
 *
 * 随导入接口返回的响应体（POST /edu/class/import 的 data），**不忽略**。
 * 结构与 StuStudentImportResult 一致：成功/失败行数 + 逐行失败原因。
 */
@Data
public class EduClassImportResult {

    /** 当前结果对应的流程：IMPORT=正式导入，CHECK=只校验，PRECHECK=预检。 */
    private String mode;
    /** 读取流程是否完成；逐行容错导入即使存在失败行也会完成。 */
    private boolean committed;
    /** 正式导入中同时存在成功和失败行。 */
    private boolean partialSuccess;

    private int total;
    private int success;
    private int fail;

    private List<ImportError> errors = new ArrayList<>();

    public void addError(int rowNum, String classCode, String reason) {
        EduClassImportResult.ImportError e = new EduClassImportResult.ImportError();
        e.setRowNum(rowNum);
        e.setClassCode(classCode);
        e.setReason(reason);
        this.errors.add(e);
    }


    /**
     * 一行导入错误（@ExcelProperty 是写方向表头：dry-run 校验报告直接写出用）。
     */
    @Data
    public static class ImportError {
        @ExcelProperty("行号")
        private int rowNum;        // 出错的是 Excel 第几行（表头算第 1 行，数据从第 2 行起）

        @ExcelProperty("班级编码")
        private String classCode;  // 该行学号（学号本身错了就原样返回，方便用户定位）

        @ExcelProperty("失败原因")
        private String reason;     // 失败原因（业务校验抛出的 message）
    }
}
