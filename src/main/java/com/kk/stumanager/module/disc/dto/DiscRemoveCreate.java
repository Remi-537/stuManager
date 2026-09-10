package com.kk.stumanager.module.disc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 申请解除处分入参。
 *
 * 说明：只能申请解除"本人已生效"的处分，且有进行中的解除申请时不可重复提交（Service 校验）。
 */
@Data
public class DiscRemoveCreate {

    /** 处分决定 ID（必填，取值 ≥1，须为本人"已生效"的处分决定） */
    @NotNull(message = "处分决定不能为空")
    private Long decisionId;

    /** 表现总结/解除理由（必填，≤1000 字符） */
    @NotBlank(message = "解除理由不能为空")
    @Size(max = 1000, message = "解除理由最长 1000 个字符")
    private String reason;
}
