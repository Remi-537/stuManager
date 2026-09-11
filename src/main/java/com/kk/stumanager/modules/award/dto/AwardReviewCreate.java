package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核入参（学院审核/学院复审两级共用）
 *
 * 层级由 reviewLevel 区分：校验谁能审、当前状态能否审、写审核记录并推进状态；
 * 目标状态由「审核层级 + 审核结论」映射决定。
 */
@Data
public class AwardReviewCreate {

    /** 申请ID（必填，≥1；须处于该审核层级对应的审核中状态） */
    @NotNull(message = "申请ID不能为空")
    @Min(value = 1, message = "申请ID不合法")
    private Long applicationId;

    /** 审核层级（必填）：1学院审核 2学院复审 */
    @NotNull(message = "审核层级不能为空")
    @Min(value = 1, message = "审核层级不合法")
    private Integer reviewLevel;

    /** 审核结论（必填）：1通过 2驳回 */
    @NotNull(message = "审核结论不能为空")
    @Min(value = 1, message = "审核结论不合法")
    private Integer result;

    /** 审核意见（可空，最长 500 个字符；append-only 留痕） */
    @Size(max = 500, message = "审核意见最长 500 个字符")
    private String opinion;
}
