package com.kk.stumanager.modules.pu.vo;

import lombok.Data;

import java.math.BigDecimal;

/** PU 分类明细出参。 */
@Data
public class PuImportCategoryVO {

    private Integer puCategory;

    private String categoryName;

    private BigDecimal puScore;

    /** 目标综测维度；9 类为空 */
    private String dimensionCode;

    private String dimensionLetter;

    private String dimensionName;
}