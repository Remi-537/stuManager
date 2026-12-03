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
 * <p>流式响应里工具调用是"分片"的：第一片给 id/name，后续片只追加 arguments 字符串， 必须按 index 累积拼完整，才能拿去执行。
 */
public final class AiToolCallParser {

    /** 一次增量片段 */
    public record Delta(int index, String id, String name, String arguments) {}

    /** 累积后的完整调用 */
    public record ToolCall(String id, String name, String arguments) {}

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AiToolCallParser() {}

    /** Compatibility parser for existing callers/tests; production consumes parseAll. */
    public static Optional<Delta> parse(AiApiType type, String rawLine) {
        return parseAll(type, rawLine).stream().findFirst();
    }

    public static List<Delta> parseAll(AiApiType type, String rawLine) {
        if (type != AiApiType.CHAT_COMPLETIONS || rawLine == null) return List.of();
        String line = rawLine.trim();
        if (line.isEmpty()
                || line.startsWith(":")
                || line.startsWith("event:")
                || line.startsWith("id:")) return List.of();
        String payload = line.startsWith("data:") ? line.substring(5).trim() : line;
        if (payload.isEmpty() || "[DONE]".equals(payload)) return List.of();
        if (payload.length() > 131072) throw new IllegalArgumentException("模型分片过大");
        try {
            Map<String, Object> root = MAPPER.readValue(payload, Map.class);
            if (!(root.get("choices") instanceof List<?> choices) || choices.isEmpty())
                return List.of();
            Map<String, Object> delta = asMap(asMap(choices.get(0)).get("delta"));
            if (!(delta.get("tool_calls") instanceof List<?> calls)) return List.of();
            List<Delta> result = new ArrayList<>();
            if (calls.size() > 8) throw new IllegalArgumentException("工具调用过多");
            for (Object item : calls) {
                Map<String, Object> call = asMap(item), function = asMap(call.get("function"));
                int index =
                        call.get("index") == null
                                ? 0
                                : Integer.parseInt(String.valueOf(call.get("index")));
                result.add(
                        new Delta(
                                index,
                                asText(call.get("id")),
                                asText(function.get("name")),
                                asText(function.get("arguments"))));
            }
            return result;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 按 index 累积分片，最终产出完整调用列表 */
    public static final class Accumulator {

        private final TreeMap<Integer, Entry> entries = new TreeMap<>();

        public void accept(Delta delta) {
            if (delta.index() < 0 || delta.index() >= 8)
                throw new IllegalArgumentException("工具索引无效");
            Entry entry = entries.computeIfAbsent(delta.index(), ignored -> new Entry());
            if (entries.size() > 8
                    || entry.arguments.length()
                                    + (delta.arguments() == null ? 0 : delta.arguments().length())
                            > 4096) throw new IllegalArgumentException("工具调用参数超过限制");
            if (delta.id() != null && !delta.id().isBlank()) {
                if (delta.id().length() > 128) throw new IllegalArgumentException("工具标识过长");
                entry.id = delta.id();
            }
            if (delta.name() != null && !delta.name().isBlank()) {
                if (delta.name().length() > 80) throw new IllegalArgumentException("工具名称过长");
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
