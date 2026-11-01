package com.kk.stumanager.modules.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 流式对话入参。
 *
 * 【为什么不把 messages 全量丢给前端拼】
 * 前端只传最近若干轮历史；RAG 参考资料由后端检索后拼进系统提示词，
 * 避免前端伪造"参考资料"绕过知识库边界。
 */
@Data
public class AiChatDTO {

    /** 模型配置 id；为空 = 使用默认配置 */
    private Long providerId;

    @NotBlank(message = "问题不能为空")
    @Size(max = 5000, message = "问题不超过 5000 个字符")
    private String question;

    /** 思考等级：none/low/high/max；为空 = 用模型配置里的默认值 */
    private String thinkingLevel;

    /** 是否启用知识库检索（默认 true） */
    private Boolean useKnowledge;

    /** 最近若干轮历史（最多 10 条，只保留 user/assistant 角色） */
    @Valid
    @Size(max = 10, message = "最多携带 10 条历史消息")
    private List<AiMessageDTO> history;
}
