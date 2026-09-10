package com.kk.stumanager.module.leave.dto;

import lombok.Data;

/**
 * 审批提交入参（第 12 课：多级审批）。
 *
 * 本课知识点（校验分层再实践）：
 * result 的 0/1 范围注解保证"格式"；"当前状态允不允许审、这个人有没有资格审"
 * 是业务规则，由 Service 用状态机 + 角色 + 数据范围三重校验。
 */
@Data
public class LeaveApproveCreate {

    /** 审批结果（必填，取值：1同意 / 0驳回） */
    @jakarta.validation.constraints.NotNull(message = "审批结果不能为空")
    @jakarta.validation.constraints.Min(value = 0, message = "审批结果只能为 0 或 1")
    @jakarta.validation.constraints.Max(value = 1, message = "审批结果只能为 0 或 1")
    private Integer result;

    /** 审批意见（可空，≤500 字符；驳回时建议填写） */
    @jakarta.validation.constraints.Size(max = 500, message = "审批意见最长 500 个字符")
    private String opinion;
}
