package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 实时综测成绩分页（含当前学年口径与筛选范围内的汇总）。 */
@Data
public class AssessScorePageVO {

    private String academicYear;
    private String formulaText;
    private String cultureNote;
    private long total;
    private BigDecimal averageScore;
    private BigDecimal maxScore;
    private BigDecimal minScore;
    private List<AssessScoreVO> records;
}
