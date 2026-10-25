package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 单学年综测汇总（“全部学年”视图的年度卡片）。 */
@Data
public class AssessYearSummaryVO {

    /** 学年（如 2026-2027） */
    private String academicYear;

    /** 参评人数 */
    private long studentCount;

    private BigDecimal averageScore;
    private BigDecimal maxScore;
    private BigDecimal minScore;
}
