package com.kk.stumanager.modules.apartment.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 公寓床位导入结果，坏行不影响其他行。 */
@Data
public class ApartmentImportResult {

    /** 当前结果对应的流程：IMPORT=正式导入，CHECK=只校验，PRECHECK=预检。 */
    private String mode;
    /** 读取流程是否完成；逐行容错导入即使存在失败行也会完成。 */
    private boolean committed;
    /** 正式导入中同时存在成功和失败行。 */
    private boolean partialSuccess;
    /** 总记录数 */
    private int total;
    /** 成功条数 */
    private int success;
    /** 失败条数 */
    private int fail;
    private List<ImportError> errors = new ArrayList<>();

    public void addError(int rowNum, String studentNo, String reason) {
        ImportError error = new ImportError();
        error.setRowNum(rowNum);
        error.setStudentNo(studentNo);
        error.setReason(reason);
        errors.add(error);
    }

    @Data
    public static class ImportError {
        /** Excel行号 */
        private int rowNum;
        /** 学号 */
        private String studentNo;
        /** 失败原因 */
        private String reason;
    }
}
