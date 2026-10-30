package com.kk.stumanager.modules.employment.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 就业协议导入结果（第 83 课）。
 *
 * 逐行容错：单行失败不影响其余行，错误明细随响应返回，前端展示后照单修正重导。
 */
@Data
public class EmploymentImportResult {

    /** 数据总行数（有学号的行） */
    private int total;

    /** 新增行数 */
    private int inserted;

    /** 更新行数（同学生+年度+单位+申请日期命中） */
    private int updated;

    /** 跳过行数（模板空行/文件内重复） */
    private int skipped;

    /** 失败行数 */
    private int fail;

    /** 失败明细，无失败时为空列表 */
    private List<ImportError> errors = new ArrayList<>();

    public void addError(String sheetName, int rowNum, String studentNo, String studentName, String reason) {
        ImportError error = new ImportError();
        error.setSheetName(sheetName);
        error.setRowNum(rowNum);
        error.setStudentNo(studentNo);
        error.setStudentName(studentName);
        error.setReason(reason);
        this.errors.add(error);
    }

    /** 一行导入错误。 */
    @Data
    public static class ImportError {

        /** Sheet 名 */
        private String sheetName;

        /** Excel 行号 */
        private int rowNum;

        /** 学号 */
        private String studentNo;

        /** 姓名 */
        private String studentName;

        /** 失败原因 */
        private String reason;
    }
}
