package com.kk.stumanager.modules.ai.enums;

/**
 * 模型调用协议类型。
 *
 * 【三种协议承载同一件事：把消息发给大模型并流式收回来】
 *  - CHAT_COMPLETIONS：OpenAI Chat Completions 规范（DeepSeek 官方兼容接口走这个）；
 *  - RESPONSES：OpenAI Responses 规范（DeepSeek 也提供 /responses 形式，便于接 Codex 类客户端）；
 *  - DASHSCOPE：阿里百炼原生协议（SSE 增量输出，请求体是 input/parameters 结构）。
 *
 * 之所以做成枚举而不是 if 字符串：新增协议时编译期就能提示所有需要补分支的地方。
 */
public enum AiApiType {

    CHAT_COMPLETIONS("Chat Completions 协议（OpenAI 兼容 / DeepSeek）"),
    RESPONSES("Responses 协议（OpenAI Responses / DeepSeek）"),
    DASHSCOPE("DashScope 原生协议（阿里百炼）");

    private final String label;

    AiApiType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 宽松解析：空值默认 Chat Completions（数据库历史行不该因枚举新增而报错） */
    public static AiApiType of(String raw) {
        if (raw == null || raw.isBlank()) {
            return CHAT_COMPLETIONS;
        }
        for (AiApiType type : values()) {
            if (type.name().equalsIgnoreCase(raw.trim())) {
                return type;
            }
        }
        return CHAT_COMPLETIONS;
    }
}
