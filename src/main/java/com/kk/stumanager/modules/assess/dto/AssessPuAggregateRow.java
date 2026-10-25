package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 已到账 PU 按学生×维度×类别的聚合行。 */
@Data
public class AssessPuAggregateRow {

    private Long studentId;
    private String dimensionCode;
    private Integer puCategory;
    private BigDecimal puScore;
    private Integer itemCount;
}
