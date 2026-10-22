package com.kk.stumanager.modules.keyed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重点建档解除入参
 *
 * 解除时必须写明原因——"为什么不再关注了"是档案的一部分，
 * 没有原因的解除会让后续接手老师无从判断。
 */
@Data
public class KeyedResolveCreate {

    /** 解除原因（必填，最长 500 个字符） */
    /** 业务字段：resolveReason */
    @NotBlank(message = "解除原因不能为空")
    @Size(max = 500, message = "解除原因最长 500 个字符")
    private String resolveReason;
}
