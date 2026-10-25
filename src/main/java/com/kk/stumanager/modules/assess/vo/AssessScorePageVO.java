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
    /** 可切换的学年列表（倒序；当前学年恒在） */
    private List<String> availableYears;
    /** 全部学年视图下的分学年汇总 */
    private List<AssessYearSummaryVO> yearSummaries;
    private List<AssessScoreVO> records;
}
