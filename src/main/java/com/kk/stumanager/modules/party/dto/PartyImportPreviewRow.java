package com.kk.stumanager.modules.party.dto;

import lombok.Data;

/** 党员档案导入预览中的一行（已解析、可直接展示）。 */
@Data
public class PartyImportPreviewRow {

    private int rowNum;

    /** 学生 / 教师 */
    private String personTypeText;

    private String userNo;

    private String name;

    /** 学生班级 / 教师学院 */
    private String unitName;

    private Integer stage;

    private String stageText;

    /** 按阶段推导的身份文案 */
    private String identityText;

    private String branchName;

    /** CREATE 新增 / SKIP 跳过 */
    private String action;

    /** 跳过或告警原因 */
    private String reason;
}
