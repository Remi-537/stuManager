package com.kk.stumanager.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 历史消息（仅 user / assistant 两种角色）。
 */
@Data
public class AiMessageDTO {

    /** user 或 assistant */
    @NotBlank(message = "消息角色不能为空")
    private String role;

    @NotBlank(message = "消息内容不能为空")
    @Size(max = 4000, message = "单条消息不超过 4000 个字符")
    private String content;
}
