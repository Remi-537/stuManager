package com.kk.stumanager.modules.student.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 组织架构导入预览结果。 */
@Data
public class OrgImportPreviewVO {

    private boolean canCommit;
    private String mode;
    private int totalRows;
    private int errorCount;
    private int warningCount;
    private List<OrgImportSheetSummary> sheets = new ArrayList<>();
    private List<OrgImportIssue> issues = new ArrayList<>();

    public boolean hasError() {
        return errorCount > 0;
    }
}
