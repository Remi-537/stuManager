package com.kk.stumanager.modules.disc.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 申诉处理入参（书记/管理员）。
 *
 * 处理结论：1维持原决定 0撤销处分；选 0 时联动处分决定状态机（已生效→已解除）。
 */
@Data
public class DiscAppealHandleCreate {

    /** 处理结果（必填，取值：1维持原决定 / 0撤销处分） */
    /** 业务字段：result */
    @NotNull(message = "处理结果不能为空")
    @Min(value = 0, message = "处理结果只能为 0 或 1")
    @Max(value = 1, message = "处理结果只能为 0 或 1")
    private Integer result;

    /** 处理意见（可空，≤500 字符） */
    /** 备注 */
    @Size(max = 500, message = "处理意见最长 500 个字符")
    private String remark;
}
