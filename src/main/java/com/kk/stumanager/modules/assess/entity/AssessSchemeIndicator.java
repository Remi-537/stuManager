package com.kk.stumanager.modules.assess.entity;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 方案-指标-权重实体：与 assess_scheme_indicator 表一一对应（中间表带属性）。
 * 多方案复用同一指标库互不影响——"选指标+配权重"的标准建模。
 * weight 为百分数（如 12.50 = 12.5%）；启用方案时校验全部叶子权重之和=100。
 */
@Data
public class AssessSchemeIndicator {

    /** 主键 */
    private Long id;

    /** 方案ID（→assess_scheme.id） */
    private Long schemeId;

    /** 叶子指标ID（→assess_indicator.id） */
    private Long indicatorId;

    /** 权重（百分数，全部叶子之和须=100） */
    private BigDecimal weight;
}
