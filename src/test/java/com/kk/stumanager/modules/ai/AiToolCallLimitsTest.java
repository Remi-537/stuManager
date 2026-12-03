package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.support.AiToolCallParser;

import org.junit.jupiter.api.Test;

class AiToolCallLimitsTest {
    @Test
    void acceptsEveryParallelToolInOneDelta() {
        String line =
                "data:"
                    + " {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"a\",\"function\":{\"name\":\"first\",\"arguments\":\"{}\"}},{\"index\":1,\"id\":\"b\",\"function\":{\"name\":\"second\",\"arguments\":\"{}\"}}]}}]}";
        var deltas = AiToolCallParser.parseAll(AiApiType.CHAT_COMPLETIONS, line);
        assertThat(deltas).hasSize(2);
        var acc = new AiToolCallParser.Accumulator();
        deltas.forEach(acc::accept);
        assertThat(acc.calls()).hasSize(2);
    }

    @Test
    void capsIndexAndArgumentAccumulation() {
        var acc = new AiToolCallParser.Accumulator();
        assertThatThrownBy(() -> acc.accept(new AiToolCallParser.Delta(8, "a", "b", "{}")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> acc.accept(new AiToolCallParser.Delta(0, "a", "b", "x".repeat(4097))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
