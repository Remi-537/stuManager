package com.kk.stumanager.modules.ai.support;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SSE 增量解析器：把三种协议各不相同的流式分片，归一成「思考 / 正文 / 结束 / 错误」四种事件。
 *
 * 【为什么要归一】前端只认一种事件格式，切换协议时前端零改动；
 * 同时把"思维链"和"正文"分开，界面才能把思考过程折叠展示。
 *
 * 各协议分片形状：
 *  - Chat：`choices[0].delta.content` / `.reasoning_content`，结束标记 `[DONE]`；
 *  - Responses：`type=response.output_text.delta` 等事件名 + `delta` 字段；
 *  - DashScope：`output.choices[0].message.content` / `.reasoning_content`。
 */
public final class AiStreamParser {

    /** 事件类型 */
    public enum Kind {
        REASONING,
        CONTENT,
        DONE,
        ERROR
    }

    /** 一条归一事件 */
    public record Event(Kind kind, String text, boolean publicSummary, boolean reasoningObserved) {
        public Event(Kind kind, String text) {
            this(kind, text, false, kind == Kind.REASONING);
        }
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AiStreamParser() {
    }

    /**
     * 解析一行 SSE 文本。
     *
     * @return 空表示该行无需处理（注释行 / 事件名行 / 未知字段）
     */
    public static Optional<Event> parse(AiApiType type, String rawLine) {
        if (rawLine == null) {
            return Optional.empty();
        }
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith(":") || line.startsWith("event:") || line.startsWith("id:")) {
            return Optional.empty();
        }
        String payload = line.startsWith("data:") ? line.substring(5).trim() : line;
        if (payload.isEmpty()) {
            return Optional.empty();
        }
        if ("[DONE]".equals(payload)) {
            return Optional.of(new Event(Kind.DONE, ""));
        }
        Map<String, Object> json;
        try {
            // readValue 到 Map：避免依赖 Jackson 树的 asText/asString 版本差异
            json = MAPPER.readValue(payload, Map.class);
        } catch (Exception ignored) {
            return Optional.empty();
        }
        return switch (type) {
            case CHAT_COMPLETIONS -> parseChat(json);
            case RESPONSES -> parseResponses(json);
            case DASHSCOPE -> parseDashScope(json);
        };
    }

    /** Chat Completions：delta 里可能同时出现 reasoning_content 与 content */
    private static Optional<Event> parseChat(Map<String, Object> json) {
        Object error = json.get("error");
        if (error != null) {
            return Optional.of(new Event(Kind.ERROR, asText(asMap(error).get("message"), "模型服务返回错误")));
        }
        Object choices = json.get("choices");
        if (!(choices instanceof List<?> list) || list.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> choice = asMap(list.get(0));
        Map<String, Object> delta = asMap(choice.get("delta"));
        String reasoning = asText(delta.get("reasoning_content"), "");
        String content = asText(delta.get("content"), "");
        if (!content.isEmpty()) {
            return Optional.of(new Event(Kind.CONTENT, content, false, !reasoning.isEmpty()));
        }
        if (!reasoning.isEmpty()) {
            return Optional.of(new Event(Kind.REASONING, reasoning));
        }
        String finish = asText(choice.get("finish_reason"), "");
        if (!finish.isEmpty()) {
            return Optional.of(new Event(Kind.DONE, ""));
        }
        return Optional.empty();
    }

    /** Responses：事件名决定语义，delta 字段是增量文本 */
    private static Optional<Event> parseResponses(Map<String, Object> json) {
        String type = asText(json.get("type"), "");
        if (type.contains("error")) {
            return Optional.of(new Event(Kind.ERROR, asText(json.get("message"), "模型服务返回错误")));
        }
        if (type.contains("completed") || type.contains("incomplete")) {
            return Optional.of(new Event(Kind.DONE, ""));
        }
        if (type.contains("delta")) {
            String delta = asText(json.get("delta"), "");
            if (delta.isEmpty()) {
                return Optional.empty();
            }
            Kind kind = type.contains("reasoning") ? Kind.REASONING : Kind.CONTENT;
            return Optional.of(new Event(
                    kind, delta, "response.reasoning_summary_text.delta".equals(type), kind == Kind.REASONING));
        }
        return Optional.empty();
    }

    /** DashScope：原生增量结构，message 里同样有 reasoning_content */
    private static Optional<Event> parseDashScope(Map<String, Object> json) {
        Object code = json.get("code");
        if (code != null) {
            return Optional.of(new Event(Kind.ERROR, asText(json.get("message"), "DashScope 返回错误")));
        }
        Map<String, Object> output = asMap(json.get("output"));
        Object choices = output.get("choices");
        if (!(choices instanceof List<?> list) || list.isEmpty()) {
            // 老接口返回 output.text 的形态
            String text = asText(output.get("text"), "");
            return text.isEmpty() ? Optional.empty() : Optional.of(new Event(Kind.CONTENT, text));
        }
        Map<String, Object> choice = asMap(list.get(0));
        Map<String, Object> message = asMap(choice.get("message"));
        String reasoning = asText(message.get("reasoning_content"), "");
        String content = asText(message.get("content"), "");
        if (!content.isEmpty()) {
            return Optional.of(new Event(Kind.CONTENT, content, false, !reasoning.isEmpty()));
        }
        if (!reasoning.isEmpty()) {
            return Optional.of(new Event(Kind.REASONING, reasoning));
        }
        String finish = asText(choice.get("finish_reason"), asText(output.get("finish_reason"), ""));
        return finish.isEmpty() ? Optional.empty() : Optional.of(new Event(Kind.DONE, ""));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static String asText(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value);
        return text.isEmpty() || "null".equals(text) ? fallback : text;
    }
}
