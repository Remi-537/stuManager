package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.enums.AiThinkingLevel;
import com.kk.stumanager.modules.ai.support.AiRequestFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 请求体构造的单元测试：断言三种协议的"思考开关/强度"落点正确。
 * 这些结构一旦写错，模型不会报错，只会静默不生效 —— 所以必须用测试钉住。
 */
@DisplayName("AI 请求体构造")
class AiRequestFactoryTest {

    private static Map<String, String> message(String role, String content) {
        return Map.of("role", role, "content", content);
    }

    @Test
    @DisplayName("Chat Completions：high 档应同时带 thinking=enabled 与 reasoning_effort=high")
    void chatCompletionsHigh() {
        Map<String, Object> body = AiRequestFactory.chatBody(
                AiApiType.CHAT_COMPLETIONS, "deepseek-v4-flash",
                List.of(message("user", "你好")), AiThinkingLevel.HIGH);

        assertThat(body).containsEntry("model", "deepseek-v4-flash").containsEntry("stream", true);
        assertThat(thinkingType(body)).isEqualTo("enabled");
        assertThat(body).containsEntry("reasoning_effort", "high");
    }

    @Test
    @DisplayName("Chat Completions：none 档应关闭 thinking 且不下发 reasoning_effort")
    void chatCompletionsNone() {
        Map<String, Object> body = AiRequestFactory.chatBody(
                AiApiType.CHAT_COMPLETIONS, "deepseek-v4-pro",
                List.of(message("user", "你好")), AiThinkingLevel.NONE);

        assertThat(thinkingType(body)).isEqualTo("disabled");
        assertThat(body).doesNotContainKey("reasoning_effort");
    }

    @Test
    @DisplayName("Responses：思考强度写在 reasoning.effort；none 即关闭")
    void responsesEffort() {
        Map<String, Object> body = AiRequestFactory.chatBody(
                AiApiType.RESPONSES, "deepseek-v4-pro",
                List.of(message("user", "你好")), AiThinkingLevel.NONE);

        @SuppressWarnings("unchecked")
        Map<String, Object> reasoning = (Map<String, Object>) body.get("reasoning");
        assertThat(reasoning).containsEntry("effort", "none");
        assertThat(body).containsKey("input").doesNotContainKey("messages");
    }

    @Test
    @DisplayName("DashScope：enable_thinking + thinking_budget 映射档位")
    void dashScopeBudget() {
        Map<String, Object> body = AiRequestFactory.chatBody(
                AiApiType.DASHSCOPE, "qwen-test",
                List.of(message("user", "你好")), AiThinkingLevel.MAX);

        @SuppressWarnings("unchecked")
        Map<String, Object> parameters = (Map<String, Object>) body.get("parameters");
        assertThat(parameters).containsEntry("enable_thinking", true)
                .containsEntry("thinking_budget", 8192)
                .containsEntry("incremental_output", true);
    }

    @Test
    @DisplayName("地址拼接：基址带不带斜杠都不出错，DashScope 只补一次 /api/v1")
    void urls() {
        assertThat(AiRequestFactory.chatUrl(AiApiType.CHAT_COMPLETIONS, "https://api.deepseek.com/"))
                .isEqualTo("https://api.deepseek.com/chat/completions");
        assertThat(AiRequestFactory.chatUrl(AiApiType.RESPONSES, "https://api.deepseek.com"))
                .isEqualTo("https://api.deepseek.com/responses");
        assertThat(AiRequestFactory.chatUrl(AiApiType.DASHSCOPE, "https://dashscope.aliyuncs.com"))
                .isEqualTo("https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation");
        assertThat(AiRequestFactory.chatUrl(AiApiType.DASHSCOPE, "https://dashscope.aliyuncs.com/api/v1"))
                .isEqualTo("https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation");
        assertThat(AiRequestFactory.embeddingUrl("https://dashscope.aliyuncs.com/compatible-mode/v1"))
                .isEqualTo("https://dashscope.aliyuncs.com/compatible-mode/v1/embeddings");
    }

    @Test
    @DisplayName("思考等级解析：兼容官方别名 minimal/medium/xhigh/ultra")
    void thinkingAliases() {
        assertThat(AiThinkingLevel.of("minimal")).isEqualTo(AiThinkingLevel.LOW);
        assertThat(AiThinkingLevel.of("medium")).isEqualTo(AiThinkingLevel.HIGH);
        assertThat(AiThinkingLevel.of("xhigh")).isEqualTo(AiThinkingLevel.HIGH);
        assertThat(AiThinkingLevel.of("ultra")).isEqualTo(AiThinkingLevel.MAX);
        assertThat(AiThinkingLevel.of(null)).isEqualTo(AiThinkingLevel.HIGH);
    }

    @SuppressWarnings("unchecked")
    private static String thinkingType(Map<String, Object> body) {
        Map<String, Object> thinking = (Map<String, Object>) body.get("thinking");
        return thinking == null ? null : String.valueOf(thinking.get("type"));
    }
}
