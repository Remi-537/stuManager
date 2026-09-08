package com.kk.stumanager.module.award.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 奖项新建/编辑入参。
 *
 * 【知识点：条件字段为什么允许 null】assessSchemeId/maxClassRank/maxCollegeRank 为 null
 * 表示"不做该项要求"——**null 在业务上是一个有意义的值（不限），不是"没填"**。
 * 所以不能加 @NotNull；Service 里用 `if (item.getAssessSchemeId() != null)` 判断是否校验。
 * 这是"可空字段承载业务语义"的常见设计，要在注释里写清楚，否则后人会以为是漏填。
 */
@Data
public class AwardItemCreate {

    /** 编辑时传（新建为 null） */
    private Long id;

    @NotBlank(message = "奖项名称不能为空")
    @Size(max = 100, message = "奖项名称最长 100 个字符")
    private String itemName;

    /** 1奖学金 2荣誉称号 3单项奖 */
    @NotNull(message = "奖项类型不能为空")
    @Min(value = 1, message = "奖项类型不合法")
    private Integer itemType;

    /** 1国家级 2省级 3校级 4院级 */
    @NotNull(message = "奖项级别不能为空")
    @Min(value = 1, message = "奖项级别不合法")
    private Integer awardLevel;

    /** 奖金金额（荣誉称号填 0） */
    @NotNull(message = "奖金金额不能为空")
    @DecimalMin(value = "0", message = "奖金金额不能为负")
    private BigDecimal amount;

    @NotNull(message = "名额不能为空")
    @Min(value = 1, message = "名额至少为 1")
    private Integer quota;

    @NotBlank(message = "评选学年不能为空")
    @Size(max = 20, message = "评选学年最长 20 个字符")
    private String academicYear;

    @NotNull(message = "申报开始日期不能为空")
    private LocalDate applyStart;

    @NotNull(message = "申报截止日期不能为空")
    private LocalDate applyEnd;

    /** 综测方案ID（NULL=不要求综测排名） */
    private Long assessSchemeId;

    /** 班级排名要求（NULL=不限） */
    @Min(value = 1, message = "班级排名要求至少为 1")
    private Integer maxClassRank;

    /** 学院排名要求（NULL=不限） */
    @Min(value = 1, message = "学院排名要求至少为 1")
    private Integer maxCollegeRank;

    /** 0否 1是：要求无未解除处分 */
    @NotNull(message = "处分限制不能为空")
    private Integer requireNoDiscipline;

    /** 0否 1是：要求已通过困难认定 */
    @NotNull(message = "困难认定要求不能为空")
    private Integer requireDifficulty;

    @Size(max = 500, message = "评选说明最长 500 个字符")
    private String remark;
}
