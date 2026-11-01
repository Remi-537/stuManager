package com.kk.stumanager.modules.ai.support;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 工具调用增量解析（仅 Chat Completions 协议）。
 *
 * 流式响应里工具调用是"分片"的：第一片给 id/name，后续片只追加 arguments 字符串，
 * 必须按 index 累积拼完整，才能拿去执行。
 */
public final class AiToolCallParser {

    /** 一次增量片段 */
    public record Delta(int index, String id, String name, String arguments) {
    }

    /** 累积后的完整调用 */
    public record ToolCall(String id, String name, String arguments) {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AiToolCallParser() {
    }

    /** 解析一行 SSE，返回工具调用增量；非本协议/无工具调用返回空 */
    public static Optional<Delta> parse(AiApiType type, String rawLine) {
        if (type != AiApiType.CHAT_COMPLETIONS || rawLine == null) {
            return Optional.empty();
        }
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith(":") || line.startsWith("event:") || line.startsWith("id:")) {
            return Optional.empty();
        }
        String payload = line.startsWith("data:") ? line.substring(5).trim() : line;
        if (payload.isEmpty() || "[DONE]".equals(payload)) {
            return Optional.empty();
        }
        try {
            Map<String, Object> json = MAPPER.readValue(payload, Map.class);
            Object choices = json.get("choices");
            if (!(choices instanceof List<?> list) || list.isEmpty()) {
                return Optional.empty();
            }
            Map<String, Object> choice = asMap(list.get(0));
            Map<String, Object> delta = asMap(choice.get("delta"));
            Object toolCalls = delta.get("tool_calls");
            if (!(toolCalls instanceof List<?> calls) || calls.isEmpty()) {
                return Optional.empty();
            }
            Map<String, Object> call = asMap(calls.get(0));
            Map<String, Object> function = asMap(call.get("function"));
            int index = call.get("index") == null ? 0 : Integer.parseInt(String.valueOf(call.get("index")));
            return Optional.of(new Delta(
                    index,
                    asText(call.get("id")),
                    asText(function.get("name")),
                    asText(function.get("arguments"))));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /** 按 index 累积分片，最终产出完整调用列表 */
    public static final class Accumulator {

        private final TreeMap<Integer, Entry> entries = new TreeMap<>();

        public void accept(Delta delta) {
            Entry entry = entries.computeIfAbsent(delta.index(), ignored -> new Entry());
            if (delta.id() != null && !delta.id().isBlank()) {
                entry.id = delta.id();
            }
            if (delta.name() != null && !delta.name().isBlank()) {
                entry.name = delta.name();
            }
            if (delta.arguments() != null) {
                entry.arguments.append(delta.arguments());
            }
        }

        public boolean isEmpty() {
            return entries.isEmpty();
        }

        public List<ToolCall> calls() {
            List<ToolCall> list = new ArrayList<>(entries.size());
            for (Map.Entry<Integer, Entry> entry : entries.entrySet()) {
                Entry value = entry.getValue();
                list.add(new ToolCall(value.id, value.name, value.arguments.toString()));
            }
            return list;
        }

        private static final class Entry {
            private String id;
            private String name;
            private final StringBuilder arguments = new StringBuilder();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
