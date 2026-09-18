package com.kk.stumanager.modules.system.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 教师导入结果
 *
 * 随导入接口返回的响应体（POST /system/teacher/import 的 data），**不忽略**。
 * 结构与学生/班级导入一致：成功/失败行数 + 逐行失败原因。
 */
@Data
public class TeacherImportResult {

    /** 读取到的数据总行数 */
    private int total;

    /** 成功建行数（dry-run 下为"校验通过行数"） */
    private int success;

    /** 失败行数 */
    private int fail;

    /** 逐行失败明细 */
    private List<ImportError> errors = new ArrayList<>();

    /** 追加一条失败明细（行号用 Excel 实际行号，表头算第 1 行） */
    public void addError(int rowNum, String userNo, String reason) {
        ImportError e = new ImportError();
        e.setRowNum(rowNum);
        e.setUserNo(userNo);
        e.setReason(reason);
        this.errors.add(e);
    }

    /**
     * 一行导入错误（@ExcelProperty 是写方向表头：dry-run 校验报告直接写出用）
     */
    @Data
    public static class ImportError {

        @ExcelProperty("行号")
        private int rowNum;

        @ExcelProperty("工号")
        private String userNo;

        @ExcelProperty("失败原因")
        private String reason;
    }
}