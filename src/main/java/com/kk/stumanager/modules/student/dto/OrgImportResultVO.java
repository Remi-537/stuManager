package com.kk.stumanager.modules.student.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 组织架构导入提交结果。 */
@Data
public class OrgImportResultVO {

    private boolean committed;
    private int collegeCreated;
    private int majorCreated;
    private int classCreated;
    private int skipped;
    private int updated;
    private long durationMs;
    private List<OrgImportIssue> issues = new ArrayList<>();
}
