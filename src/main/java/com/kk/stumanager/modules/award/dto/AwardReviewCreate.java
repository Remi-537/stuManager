package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 审核入参：result 1通过 0驳回。层级由登录人的权限与申请当前状态推导，前端不传。 */
@Data
public class AwardReviewCreate {

    @NotNull(message = "请选择报名记录")
    private Long applicationId;

    @NotNull(message = "请选择审核结论")
    @Min(value = 0, message = "审核结论只能为 0 或 1")
    @Max(value = 1, message = "审核结论只能为 0 或 1")
    private Integer result;

    @Size(max = 500, message = "审核意见最长 500 字")
    private String opinion;
}
