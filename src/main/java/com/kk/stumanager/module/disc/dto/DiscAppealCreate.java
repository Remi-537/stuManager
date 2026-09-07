package com.kk.stumanager.module.disc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DiscAppealCreate {

    @NotNull(message = "被申诉的处分决定不能为空")
    private Long decisionId;

    @NotBlank(message = "申诉理由不能为空")
    @Size(max = 1000, message = "申诉理由最长 1000 个字符")
    private String reason;
}
