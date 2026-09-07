package com.kk.stumanager.module.disc.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DiscAppealHandleCreate {

    /** 处理结果：1维持原决定 0撤销处分 */
    @NotNull(message = "处理结果不能为空")
    @Min(value = 0, message = "处理结果只能为 0 或 1")
    @Max(value = 1, message = "处理结果只能为 0 或 1")
    private Integer result;

    @Size(max = 500, message = "处理意见最长 500 个字符")
    private String remark;
}
