package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核入参（第 44 课项 9 起为单级审核：一次审批直接定结果）
 *
 * 通过→复审通过(3，进候选池)、驳回→复审驳回(4，终态)，由 result 单参数映射；
 * reviewLevel 字段保留仅为兼容旧调用，服务端已不再据其分流（可空、可乱传，均无效）。
 */
@Data
public class AwardReviewCreate {

    /** 申请ID（必填，≥1；须为待审核 0 或历史学院通过 1，且奖项处于审核阶段） */
    @NotNull(message = "申请ID不能为空")
    @Min(value = 1, message = "申请ID不合法")
    private Long applicationId;

    /** 审核层级（可空，历史字段）：1学院审核 2学院复审；单级审核后该字段无效，服务端忽略 */
    @Min(value = 1, message = "审核层级不合法")
    private Integer reviewLevel;

    /** 审核结论（必填）：1通过 2驳回（只有两档，补 @Max 防 3+ 脏码进 AwardReviewResult.of → 500） */
    @NotNull(message = "审核结论不能为空")
    @Min(value = 1, message = "审核结论不合法")
    @Max(value = 2, message = "审核结论不合法")
    private Integer result;

    /** 审核意见（可空，最长 500 个字符；append-only 留痕） */
    @Size(max = 500, message = "审核意见最长 500 个字符")
    private String opinion;
}
