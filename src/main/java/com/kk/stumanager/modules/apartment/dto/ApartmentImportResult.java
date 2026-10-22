package com.kk.stumanager.modules.apartment.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 公寓床位导入结果，坏行不影响其他行。 */
@Data
public class ApartmentImportResult {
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
