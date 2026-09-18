package com.kk.stumanager.modules.apartment.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 公寓床位导入结果，坏行不影响其他行。 */
@Data
public class ApartmentImportResult {
    private int total;
    private int success;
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
        private int rowNum;
        private String studentNo;
        private String reason;
    }
}
