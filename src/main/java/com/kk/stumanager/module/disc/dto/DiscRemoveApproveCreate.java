package com.kk.stumanager.module.disc.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DiscRemoveApproveCreate {

    @NotNull(message = "审批结果不能为空")
    @Min(value = 0, message = "审批结果只能为 0 或 1")
    @Max(value = 1, message = "审批结果只能为 0 或 1")
    private Integer result;

    @Size(max = 500, message = "审批意见最长 500 个字符")
    private String remark;
}
