package com.kk.stumanager.modules.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 对话请求；历史由服务端按用户和会话维护，兼容保留的history字段不被发送给模型。 */
@Data
public class AiChatDTO {

    /** 服务端会话标识；为空创建新会话。 */
    @jakarta.validation.constraints.Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", message = "会话标识无效")
    private String conversationId;

    /** 重新生成时传入该会话最新一次已完成回复的标识。 */
    @jakarta.validation.constraints.Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", message = "回复标识无效")
    private String regenerateReplyId;

    /** 编辑末轮提问时允许用新的问题替换这一轮。 */
    private Boolean replaceLatestQuestion;

    /** 模型配置 id；为空 = 使用默认配置 */
    private Long providerId;

    @NotBlank(message = "问题不能为空")
    @Size(max = 5000, message = "问题不超过 5000 个字符")
    private String question;

    /** 本会话的附件标识；后端绑定后可供后续问答复用。 */
    @Size(max = 5, message = "每个会话最多使用 5 个附件")
    private List<@NotBlank(message = "附件标识不能为空") @Size(max = 36, message = "附件标识无效") String> attachmentIds;

    /** 思考等级：none/low/high/max；为空 = 用模型配置里的默认值 */
    private String thinkingLevel;

    /** 是否启用知识库检索（默认 true） */
    private Boolean useKnowledge;

    /** 工作区完成对话后，将可信历史保存到本人归档。 */
    private Boolean saveHistory;

    /** 未传时兼容旧客户端；显式关闭时本轮不声明公开联网工具。 */
    private Boolean webSearch;

    /** 已废弃，仅兼容旧客户端；服务端忽略，防止伪造或跨账户历史。 */
    @Deprecated
    @Valid
    @Size(max = 20, message = "最多携带 20 条历史消息")
    private List<AiMessageDTO> history;
}
