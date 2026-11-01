package com.kk.stumanager.modules.ai.support;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.enums.AiThinkingLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * 请求体构造器：把「一次对话」翻译成三种协议各自的 JSON 结构。
 *
 * 【为什么单独抽出来】三种协议的差异全在这里，Service 只负责发 HTTP 和转发流；
 * 抽成纯函数后可以写单元测试断言 JSON 结构，不用起 Spring 容器、不用真调模型。
 *
 * 协议要点（2026-11 官方文档核对）：
 *  - Chat Completions：`thinking.type` 开关 + `reasoning_effort` 强度；
 *  - Responses：`reasoning.effort`（none 即关闭）；
 *  - DashScope：`parameters.enable_thinking` + `parameters.thinking_budget`。
 */
public final class AiRequestFactory {

    private AiRequestFactory() {
    }

    /** 对话请求地址：按协议拼路径，容忍 baseUrl 末尾带不带斜杠 */
    public static String chatUrl(AiApiType type, String baseUrl) {
        String base = trimSlash(baseUrl);
        return switch (type) {
            case CHAT_COMPLETIONS -> base + "/chat/completions";
            case RESPONSES -> base + "/responses";
            case DASHSCOPE -> base.contains("/api/v1")
                    ? base + "/services/aigc/text-generation/generation"
                    : base + "/api/v1/services/aigc/text-generation/generation";
        };
    }

    /** 向量接口地址：基址一般已是 compatible-mode/v1 */
    public static String embeddingUrl(String baseUrl) {
        return trimSlash(baseUrl) + "/embeddings";
    }

    /**
     * 构造对话请求体。
     *
     * @param messages 已含系统提示词与历史的消息列表（role/content 均为字符串）
     * @param level    思考等级（不会被序列化成 null）
     */
    public static Map<String, Object> chatBody(AiApiType type, String model,
                                               List<? extends Map<String, ?>> messages, AiThinkingLevel level) {
        return chatBody(type, model, messages, level, List.of());
    }

    /**
     * 带工具的对话请求体。
     *
     * 【只对 Chat Completions 生效】其余两种协议的 function calling 结构不同，
     * 未验证前不启用，避免"给了工具但模型不认"的静默异常。
     *
     * @param tools OpenAI function calling 定义；空列表表示不启用工具
     */
    public static Map<String, Object> chatBody(AiApiType type, String model,
                                               List<? extends Map<String, ?>> messages,
                                               AiThinkingLevel level,
                                               List<Map<String, Object>> tools) {
        return switch (type) {
            case CHAT_COMPLETIONS -> chatCompletionsBody(model, messages, level, tools);
            case RESPONSES -> responsesBody(model, messages, level);
            case DASHSCOPE -> dashScopeBody(model, messages, level);
        };
    }

    private static Map<String, Object> chatCompletionsBody(String model,
                                                           List<? extends Map<String, ?>> messages,
                                                           AiThinkingLevel level,
                                                           List<Map<String, Object>> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", new ArrayList<>(messages));
        body.put("stream", true);

        Map<String, Object> thinking = new LinkedHashMap<>();
        thinking.put("type", level == AiThinkingLevel.NONE ? "disabled" : "enabled");
        body.put("thinking", thinking);

        // 官方口径：reasoning_effort 只认 low/high/max；关闭思考时不再传强度
        if (level != AiThinkingLevel.NONE) {
            body.put("reasoning_effort", level.getCode());
        }
        if (tools != null && !tools.isEmpty()) {
            body.put("tools", tools);
            body.put("tool_choice", "auto");
        }
        return body;
    }

    private static Map<String, Object> responsesBody(String model, List<? extends Map<String, ?>> messages,
                                                     AiThinkingLevel level) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", new ArrayList<>(messages));
        body.put("stream", true);

        Map<String, Object> reasoning = new LinkedHashMap<>();
        reasoning.put("effort", level.getCode()); // none/low/high/max
        body.put("reasoning", reasoning);
        return body;
    }

    private static Map<String, Object> dashScopeBody(String model, List<? extends Map<String, ?>> messages,
                                                     AiThinkingLevel level) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("messages", new ArrayList<>(messages));

        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("result_format", "message");
        parameters.put("incremental_output", true);
        parameters.put("enable_thinking", level != AiThinkingLevel.NONE);
        if (level != AiThinkingLevel.NONE) {
            parameters.put("thinking_budget", level.getBudget());
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", input);
        body.put("parameters", parameters);
        body.put("stream", true);
        return body;
    }

    /**
     * 构造向量请求体。
     *
     * @param dimensions 维度；null/0 时不传，交给模型默认值（text-embedding-v4 默认 1024）
     */
    public static Map<String, Object> embeddingBody(String model, List<String> inputs, Integer dimensions) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("input", new ArrayList<>(inputs));
        body.put("encoding_format", "float");
        if (dimensions != null && dimensions > 0) {
            body.put("dimensions", dimensions);
        }
        return body;
    }

    /** 协议展示名（错误提示里用，避免前端再维护一份映射） */
    public static String label(AiApiType type) {
        return type == null ? AiApiType.CHAT_COMPLETIONS.getLabel() : type.getLabel();
    }

    /** 小写归一：某些服务对模型名大小写敏感，这里只做 trim，不改大小写 */
    public static String normalizeModel(String model) {
        return model == null ? "" : model.trim();
    }

    /** 判断是否为本地/内网地址（日志脱敏用） */
    public static boolean looksLocal(String url) {
        String lower = url == null ? "" : url.toLowerCase(Locale.ROOT);
        return lower.contains("localhost") || lower.contains("127.0.0.1") || lower.contains("host.docker.internal");
    }

    private static String trimSlash(String baseUrl) {
        String value = baseUrl == null ? "" : baseUrl.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
