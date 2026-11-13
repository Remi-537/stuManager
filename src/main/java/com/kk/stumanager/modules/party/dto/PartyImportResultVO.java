package com.kk.stumanager.modules.party.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 党员档案导入提交结果。 */
@Data
public class PartyImportResultVO {

    private boolean committed;
    private int created;
    private int skipped;
    private long durationMs;
    private List<PartyImportIssue> issues = new ArrayList<>();
}
