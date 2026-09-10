package com.kk.stumanager.module.award.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核入参（学院/学校两级共用）。
 *
 * 【知识点：两级审核共用一个 DTO + 一个 Service 方法】
 *   层级由 reviewLevel 区分，处理逻辑是"校验谁能审 + 当前状态能不能审 + 写审核记录 + 推状态"，
 *   只有"目标状态"不同——用 (层级, 结论) → 目标状态 的映射表解决，
 *   比写两个方法更少重复（DRY），也更难漏改（新增层级只改映射）。
 */
@Data
public class AwardReviewCreate {

    /** 申请ID（必填；≥1，须处于该审核层级对应的审核中状态） */
    @NotNull(message = "申请ID不能为空")
    @Min(value = 1, message = "申请ID不合法")
    private Long applicationId;

    /** 审核层级：1学院 2学校（必填；≥1，决定权限点与目标状态流转） */
    @NotNull(message = "审核层级不能为空")
    @Min(value = 1, message = "审核层级不合法")
    private Integer reviewLevel;

    /** 审核结论：1通过 2驳回（必填；≥1，驳回时意见建议填写） */
    @NotNull(message = "审核结论不能为空")
    @Min(value = 1, message = "审核结论不合法")
    private Integer result;

    /** 审核意见（可空；最长 500 个字符，append-only 留痕） */
    @Size(max = 500, message = "审核意见最长 500 个字符")
    private String opinion;
}
