package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.support.AiToolCallParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 工具调用分片解析：流式返回的 tool_calls 必须按 index 拼完整才能执行。
 */
@DisplayName("AI 工具调用解析")
class AiToolCallParserTest {

    private static final AiApiType TYPE = AiApiType.CHAT_COMPLETIONS;

    @Test
    @DisplayName("name/id 先到、arguments 分片后到，累积后得到完整调用")
    void accumulateFragments() {
        AiToolCallParser.Accumulator accumulator = new AiToolCallParser.Accumulator();

        AiToolCallParser.parse(TYPE,
                "data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"call_a\","
                        + "\"function\":{\"name\":\"get_current_time\",\"arguments\":\"\"}}]}}]}")
                .ifPresent(accumulator::accept);
        AiToolCallParser.parse(TYPE,
                "data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,"
                        + "\"function\":{\"arguments\":\"{\\\"timezone\\\":\\\"Asia/Shanghai\\\"}\"}}]}}]}")
                .ifPresent(accumulator::accept);

        List<AiToolCallParser.ToolCall> calls = accumulator.calls();
        assertThat(calls).hasSize(1);
        assertThat(calls.get(0).id()).isEqualTo("call_a");
        assertThat(calls.get(0).name()).isEqualTo("get_current_time");
        assertThat(calls.get(0).arguments()).isEqualTo("{\"timezone\":\"Asia/Shanghai\"}");
    }

    @Test
    @DisplayName("普通正文分片不产生工具调用；非 Chat 协议直接忽略")
    void ignoresNonToolChunks() {
        AiToolCallParser.Accumulator accumulator = new AiToolCallParser.Accumulator();

        AiToolCallParser.parse(TYPE, "data: {\"choices\":[{\"delta\":{\"content\":\"你好\"}}]}")
                .ifPresent(accumulator::accept);
        AiToolCallParser.parse(AiApiType.RESPONSES,
                "data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0}]}}]}")
                .ifPresent(accumulator::accept);
        AiToolCallParser.parse(TYPE, "data: [DONE]").ifPresent(accumulator::accept);

        assertThat(accumulator.isEmpty()).isTrue();
        assertThat(AiToolCallParser.parse(TYPE, ": ping")).isEmpty();
        Optional<AiToolCallParser.Delta> delta = AiToolCallParser.parse(TYPE,
                "data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":1,\"id\":\"b\","
                        + "\"function\":{\"name\":\"x\",\"arguments\":\"{}\"}}]}}]}");
        assertThat(delta).isPresent();
        assertThat(delta.get().index()).isEqualTo(1);
    }
}
