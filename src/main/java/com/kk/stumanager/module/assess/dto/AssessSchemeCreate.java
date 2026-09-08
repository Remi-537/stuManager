package com.kk.stumanager.module.assess.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 方案创建/编辑入参。
 * 指标+权重一起提交（整批重建：编辑 = 删旧权重 + 批量插新）；
 * 启用时由 Service 校验全部叶子权重之和 = 100（DTO 校验不了跨行规则）。
 */
@Data
public class AssessSchemeCreate {

    @NotBlank(message = "方案名称不能为空")
    @Size(max = 100, message = "方案名称最长 100 个字符")
    private String name;

    @NotBlank(message = "学年不能为空")
    @Size(max = 20, message = "学年最长 20 个字符")
    private String academicYear;

    /** 学期：1上 2下 */
    @NotNull(message = "学期不能为空")
    private Integer term;

    @NotNull(message = "打分开始日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "打分截止日期不能为空")
    private LocalDate endDate;

    /** 选定的叶子指标与权重（至少一项） */
    @NotEmpty(message = "至少配置一个指标")
    private List<IndicatorWeight> indicators;

    /**
     * 指标-权重行（内嵌载体：方案细节的行级字段）。
     */
    @Data
    public static class IndicatorWeight {

        @NotNull(message = "指标不能为空")
        private Long indicatorId;

        /** 权重（百分数，如 12.50 = 12.5%；启用时校验总和=100） */
        @NotNull(message = "权重不能为空")
        @DecimalMin(value = "0.01", message = "权重必须大于 0")
        private BigDecimal weight;
    }
}
