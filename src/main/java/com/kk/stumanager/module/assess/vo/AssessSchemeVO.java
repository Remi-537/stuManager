package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 测评方案 VO（分页列表项）。
 * statusText 由 Service 翻译；权重明细不随列表返回——编辑时单独查
 * GET /assess/scheme/{id}/indicators（列表页不背明细，详情按需取）。
 */
@Data
public class AssessSchemeVO {

    private Long id;

    private String name;

    private String academicYear;

    /** 学期：1上 2下 */
    private Integer term;

    /** 状态：0草稿 1启用 2锁定 */
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private LocalDate startDate;

    private LocalDate endDate;

    /** 配置的叶子指标数（列表页展示"含 N 项指标"） */
    private Integer indicatorCount;

    private LocalDateTime createTime;

    /**
     * 方案权重明细行（仅详情接口返回；分页列表该字段为 null）。
     */
    @Data
    public static class IndicatorWeightVO {

        private Long indicatorId;

        /** 指标名称（JOIN 带出） */
        private String indicatorName;

        /** 指标编码 */
        private String indicatorCode;

        /** 权重（百分数） */
        private BigDecimal weight;
    }

    /** 权重明细（详情接口填充） */
    private List<IndicatorWeightVO> indicators;
}
