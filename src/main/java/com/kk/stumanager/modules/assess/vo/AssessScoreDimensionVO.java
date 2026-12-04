package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 实时综测成绩中的五维明细。 */
@Data
public class AssessScoreDimensionVO {

    private String dimensionCode;
    private String dimensionName;
    /** 官方字母 A/B/C/D/E */
    private String letter;
    /** PU 维 = 已到账 PU 合计；CULTURE 为手工录入的最终成绩，未录入为 null */
    private BigDecimal rawValue;
    private BigDecimal baseScore;
    /** PU 维 = 基础分 + PU，可超过 100；CULTURE 为录入成绩，未录入暂按 0.00 */
    private BigDecimal score;
    private BigDecimal weight;
    private BigDecimal weightedScore;
    /** 0 正常 / 1 未录入 */
    private Integer status;
    private String statusText;
    private Boolean pending;
    /** 分数来源说明 */
    private String scoreSourceText;
    /** 该维度的 PU 类别构成；CULTURE 为空 */
    private List<AssessScorePuDetailVO> puDetails;
}
