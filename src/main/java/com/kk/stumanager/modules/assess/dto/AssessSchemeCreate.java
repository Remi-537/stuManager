package com.kk.stumanager.modules.assess.dto;

import jakarta.validation.Valid;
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
 * 测评方案创建/编辑入参
 *
 * 指标与权重一起提交（整批重建：编辑 = 删旧权重 + 批量插新）；
 * 启用时由 Service 校验全部叶子权重之和 = 100。
 * 第 43 课"方案院级化"：归属学院按角色口径处理——admin 必传 collegeId；
 * 教师（dean/secretary）忽略本字段、强制写自己账号的学院；编辑不改归属学院。
 */
@Data
public class AssessSchemeCreate {

    /** 方案名称（必填；最长 100 个字符，同名校验由 Service 负责） */
    /** 姓名 */
    @NotBlank(message = "方案名称不能为空")
    @Size(max = 100, message = "方案名称最长 100 个字符")
    private String name;

    /** 评选学年（必填；格式如 2025-2026，最长 20 个字符） */
    /** 业务字段：academicYear */
    @NotBlank(message = "学年不能为空")
    @Size(max = 20, message = "学年最长 20 个字符")
    private String academicYear;

    /** 学期：1上学期 2下学期（必填） */
    /** 业务字段：term */
    @NotNull(message = "学期不能为空")
    private Integer term;

    /** 打分开始日期（必填；格式 yyyy-MM-dd） */
    /** 业务字段：startDate */
    @NotNull(message = "打分开始日期不能为空")
    private LocalDate startDate;

    /** 打分截止日期（必填；格式 yyyy-MM-dd，须晚于开始日期，启用时须晚于当天） */
    /** 业务字段：endDate */
    @NotNull(message = "打分截止日期不能为空")
    private LocalDate endDate;

    /** 选定的叶子指标与权重列表（必填；权重和须为 100 才能启用）。加 @Valid 才会级联校验元素内部的 @NotNull/@DecimalMin。 */
    /** 业务字段：indicators */
    @NotEmpty(message = "至少配置一个指标")
    @Valid
    private List<IndicatorWeight> indicators;

    /** 归属学院（第 43 课；admin 新建必填，教师侧忽略此字段——强制本院） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 指标-权重行（内嵌载体：方案细节的行级字段）。
     */
    @Data
    public static class IndicatorWeight {

        /** 叶子指标ID（必填；须为二级叶子指标，一级维度不可打分） */
        /** 业务字段：indicatorId */
        @NotNull(message = "指标不能为空")
        private Long indicatorId;

        /** 权重（必填，百分数，如 12.50 = 12.5%；须大于 0，启用时全部叶子之和须为 100） */
        /** 业务字段：weight */
        @NotNull(message = "权重不能为空")
        @DecimalMin(value = "0.01", message = "权重必须大于 0")
        private BigDecimal weight;
    }
}
