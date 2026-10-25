package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 实时综测成绩中某一维度的 PU 类别构成。 */
@Data
public class AssessScorePuDetailVO {

    private Integer puCategory;
    private String categoryName;
    private BigDecimal puScore;
    private Integer itemCount;
}
