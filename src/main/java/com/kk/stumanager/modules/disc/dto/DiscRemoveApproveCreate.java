package com.kk.stumanager.modules.disc.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 解除申请审批入参（书记/院长）。
 *
 * 批准时联动处分状态机（已生效→已解除）；驳回仅结束本次申请，学生可重新提交。
 */
@Data
public class DiscRemoveApproveCreate {

    /** 审批结果（必填，取值：1批准 / 0驳回） */
    /** 业务字段：result */
    @NotNull(message = "审批结果不能为空")
    @Min(value = 0, message = "审批结果只能为 0 或 1")
    @Max(value = 1, message = "审批结果只能为 0 或 1")
    private Integer result;

    /** 审批意见（可空，≤500 字符） */
    /** 备注 */
    @Size(max = 500, message = "审批意见最长 500 个字符")
    private String remark;
}
