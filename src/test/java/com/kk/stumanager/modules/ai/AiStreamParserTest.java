package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.support.AiStreamParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SSE 分片解析测试：三种协议的分片形状不同，前端只认归一后的四种事件。
 */
@DisplayName("AI 流式解析")
class AiStreamParserTest {

    @Test
    void preservesThinkingSignalWhenTheSameDeltaAlsoContainsVisibleText() {
        var event = AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS,
                "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"内部片段\",\"content\":\"正文\"}}]}");
        assertThat(event).get().satisfies(item -> {
            assertThat(item.kind()).isEqualTo(AiStreamParser.Kind.CONTENT);
            assertThat(item.text()).isEqualTo("正文");
            assertThat(item.reasoningObserved()).isTrue();
            assertThat(item.publicSummary()).isFalse();
        });
    }

    @Test
    @DisplayName("Chat：delta.content 归一为正文，delta.reasoning_content 归一为思考")
    void chatDeltas() {
        Optional<AiStreamParser.Event> content = AiStreamParser.parse(
                AiApiType.CHAT_COMPLETIONS,
                "data: {\"choices\":[{\"delta\":{\"content\":\"您好\"}}]}");
        assertThat(content).isPresent();
        assertThat(content.get().kind()).isEqualTo(AiStreamParser.Kind.CONTENT);
        assertThat(content.get().text()).isEqualTo("您好");

        Optional<AiStreamParser.Event> reasoning = AiStreamParser.parse(
                AiApiType.CHAT_COMPLETIONS,
                "data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先想一下\"}}]}");
        assertThat(reasoning).isPresent();
        assertThat(reasoning.get().kind()).isEqualTo(AiStreamParser.Kind.REASONING);
        assertThat(reasoning.get().publicSummary()).isFalse();
    }

    @Test
    @DisplayName("Chat：[DONE] 归一为结束；error 字段归一为错误")
    void chatDoneAndError() {
        assertThat(AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS, "data: [DONE]"))
                .get()
                .extracting(AiStreamParser.Event::kind)
                .isEqualTo(AiStreamParser.Kind.DONE);

        Optional<AiStreamParser.Event> error = AiStreamParser.parse(
                AiApiType.CHAT_COMPLETIONS, "data: {\"error\":{\"message\":\"额度不足\"}}");
        assertThat(error).isPresent();
        assertThat(error.get().kind()).isEqualTo(AiStreamParser.Kind.ERROR);
        assertThat(error.get().text()).isEqualTo("额度不足");
    }

    @Test
    @DisplayName("Responses：按事件名判定正文/思考/结束")
    void responsesEvents() {
        Optional<AiStreamParser.Event> text = AiStreamParser.parse(
                AiApiType.RESPONSES,
                "data: {\"type\":\"response.output_text.delta\",\"delta\":\"答\"}");
        assertThat(text).get().extracting(AiStreamParser.Event::kind).isEqualTo(AiStreamParser.Kind.CONTENT);

        Optional<AiStreamParser.Event> reasoning = AiStreamParser.parse(
                AiApiType.RESPONSES,
                "data: {\"type\":\"response.reasoning_summary_text.delta\",\"delta\":\"想\"}");
        assertThat(reasoning).get().extracting(AiStreamParser.Event::kind).isEqualTo(AiStreamParser.Kind.REASONING);
        assertThat(reasoning).get().extracting(AiStreamParser.Event::publicSummary).isEqualTo(true);

        Optional<AiStreamParser.Event> done = AiStreamParser.parse(
                AiApiType.RESPONSES, "data: {\"type\":\"response.completed\"}");
        assertThat(done).get().extracting(AiStreamParser.Event::kind).isEqualTo(AiStreamParser.Kind.DONE);
    }

    @Test
    @DisplayName("DashScope：output.choices[0].message 的 content / reasoning_content")
    void dashScopeEvents() {
        Optional<AiStreamParser.Event> content = AiStreamParser.parse(
                AiApiType.DASHSCOPE,
                "data: {\"output\":{\"choices\":[{\"message\":{\"content\":\"您好\"},\"finish_reason\":\"null\"}]}}");
        assertThat(content).get().extracting(AiStreamParser.Event::kind).isEqualTo(AiStreamParser.Kind.CONTENT);

        Optional<AiStreamParser.Event> reasoning = AiStreamParser.parse(
                AiApiType.DASHSCOPE,
                "data: {\"output\":{\"choices\":[{\"message\":{\"reasoning_content\":\"推理\"}}]}}");
        assertThat(reasoning).get().extracting(AiStreamParser.Event::kind).isEqualTo(AiStreamParser.Kind.REASONING);
    }

    @Test
    @DisplayName("无关行（注释/事件名/空行/非 JSON）一律忽略")
    void ignoresNoise() {
        assertThat(AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS, ": keep-alive")).isEmpty();
        assertThat(AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS, "event: message")).isEmpty();
        assertThat(AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS, "")).isEmpty();
        assertThat(AiStreamParser.parse(AiApiType.CHAT_COMPLETIONS, "data: not-json")).isEmpty();
    }
}
