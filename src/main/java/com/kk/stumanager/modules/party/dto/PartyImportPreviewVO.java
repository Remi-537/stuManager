package com.kk.stumanager.modules.party.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 党员档案导入预览结果（dry-run，不写库）。 */
@Data
public class PartyImportPreviewVO {

    private boolean canCommit;
    private String mode;
    private int totalRows;
    private int createCount;
    private int skipCount;
    private int errorCount;
    private int warningCount;
    private List<PartyImportPreviewRow> rows = new ArrayList<>();
    private List<PartyImportIssue> issues = new ArrayList<>();

    public boolean hasError() {
        return errorCount > 0;
    }
}
