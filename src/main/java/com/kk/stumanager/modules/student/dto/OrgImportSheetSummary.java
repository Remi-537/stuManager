package com.kk.stumanager.modules.student.dto;

import lombok.Data;

/** 组织架构导入：某个 Sheet 的统计。 */
@Data
public class OrgImportSheetSummary {

    private String sheet;
    private int total;
    private int create;
    private int skip;
    private int update;
    private int error;
}
