package com.kk.stumanager.module.assess.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 指标维护入参（新建/编辑）。
 * level 不由前端传——由 parentId 推导（parent=0 → 一级；否则二级），
 * 防止前端传错层级造成"孤儿叶子"。
 */
@Data
public class AssessIndicatorCreate {

    /** 编辑时传（新建为 null） */
    private Long id;

    /** 父指标ID（0=一级维度；否则叶子） */
    @NotNull(message = "父指标不能为空")
    @Min(value = 0, message = "父指标不合法")
    private Long parentId;

    @NotBlank(message = "指标名称不能为空")
    @Size(max = 100, message = "指标名称最长 100 个字符")
    private String name;

    @NotBlank(message = "指标编码不能为空")
    @Size(max = 50, message = "指标编码最长 50 个字符")
    private String code;

    /** 满分（仅叶子生效；统一 100 便于加权） */
    @NotNull(message = "满分不能为空")
    @DecimalMin(value = "1", message = "满分必须大于 0")
    private BigDecimal maxScore;

    private Integer sort;
}
