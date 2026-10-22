package com.kk.stumanager.modules.leave.dto;

import lombok.Data;

/**
 * 审批提交入参。
 *
 * result 的取值范围由注解校验；当前状态是否允许审批、审批人是否有资格由 Service 用状态机、角色与数据范围校验。
 */
@Data
public class LeaveApproveCreate {

    /** 审批结果（必填，取值：1同意 / 0驳回） */
    /** 业务字段：result */
    @jakarta.validation.constraints.NotNull(message = "审批结果不能为空")
    @jakarta.validation.constraints.Min(value = 0, message = "审批结果只能为 0 或 1")
    @jakarta.validation.constraints.Max(value = 1, message = "审批结果只能为 0 或 1")
    private Integer result;

    /** 审批意见（可空，≤500 字符，驳回时建议填写） */
    /** 业务字段：opinion */
    @jakarta.validation.constraints.Size(max = 500, message = "审批意见最长 500 个字符")
    private String opinion;
}
