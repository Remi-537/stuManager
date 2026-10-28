package com.kk.stumanager.modules.enlist.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 征兵导入结果（花名册 / 学费资助共用）。
 *
 * 逐行容错：单行失败不影响其余行，错误明细随响应返回，前端展示后照单修正重导。
 */
@Data
public class EnlistImportResult {

    /** 数据总行数（不含表头） */
    private int total;

    /** 成功行数 */
    private int success;

    /** 失败行数 */
    private int fail;

    /** 失败明细，无失败时为空列表 */
    private List<ImportError> errors = new ArrayList<>();

    /** 记一行导入错误 */
    public void addError(int rowNum, String studentNo, String idCard, String reason) {
        addError(null, rowNum, studentNo, idCard, reason);
    }

    /** 记一行导入错误（带 Sheet 名，多 Sheet 文件定位用） */
    public void addError(String sheetName, int rowNum, String studentNo, String idCard, String reason) {
        ImportError error = new ImportError();
        error.setSheetName(sheetName);
        error.setRowNum(rowNum);
        error.setStudentNo(studentNo);
        error.setIdCard(idCard);
        error.setReason(reason);
        this.errors.add(error);
    }

    /** 一行导入错误。 */
    @Data
    public static class ImportError {

        /** Sheet 名（多 Sheet 工作簿定位用；单表文件为 null） */
        @ExcelProperty("Sheet")
        private String sheetName;

        /** Excel 行号（表头第 1 行，数据从第 2 行起） */
        @ExcelProperty("行号")
        private int rowNum;

        /** 学号（花名册失败时返回，便于定位） */
        @ExcelProperty("学号")
        private String studentNo;

        /** 身份证号（学费资助失败时返回，便于定位） */
        @ExcelProperty("身份证号")
        private String idCard;

        /** 失败原因 */
        @ExcelProperty("失败原因")
        private String reason;
    }
}
