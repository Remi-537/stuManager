package com.kk.stumanager.modules.ai.support;

import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 检索查询改写器。
 *
 * 【为什么改写】用户口语化提问（"我请假要几天批"）与制度原文用词不一致，直接拿原句做向量检索
 * 召回率低。先用一次轻量 LLM 调用把问题改写成"检索式"（补全正式术语、保留制度名/编号），
 * 再拿改写结果去检索；改写失败或与原文相同则退回原句，不影响主链路。
 *
 * 【成本控制】非流式、max_tokens 80、temperature 0、超时 8s；只对 Chat Completions 协议生效
 * （其它协议的请求结构不同，未验证前不冒险）。改写结果就是「知识库功能的那个模型」，
 * 不额外引入模型配置。
 */
@Component
public class AiQueryRewriter {

    private static final Logger log = LoggerFactory.getLogger(AiQueryRewriter.class);

    private static final int MAX_REWRITE_LENGTH = 120;

    private static final String SYSTEM_PROMPT = "你是检索查询改写器。把用户问题改写成一条适合知识库全文检索的查询："
            + "保留专有名词、制度名称、条款编号，补充同义正式表述，去掉寒暄与语气词。"
            + "只输出改写后的查询本身，不要解释、不要引号、不超过 60 字。";

    private final boolean enabled;

    private final AiProviderService providerService;

    private final AiSecretCodec secretCodec;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public AiQueryRewriter(@Value("${app.ai.rag.rewrite-enabled:false}") boolean enabled,
                           AiProviderService providerService,
                           AiSecretCodec secretCodec) {
        this.enabled = enabled;
        this.providerService = providerService;
        this.secretCodec = secretCodec;
    }

    /**
     * @return 改写后的检索式；未启用 / 非 Chat 协议 / 调用失败 / 与原文无差异时返回 null
     */
    public String rewrite(String question) {
        if (!enabled || question == null || question.isBlank()) {
            return null;
        }
        AiProvider provider;
        try {
            provider = providerService.requireDefault();
        } catch (Exception e) {
            return null;
        }
        if (AiApiType.of(provider.getApiType()) != AiApiType.CHAT_COMPLETIONS) {
            return null;
        }
        String apiKey = secretCodec.decode(provider.getApiKey());
        if (apiKey == null || apiKey.isBlank() || provider.getChatModel() == null) {
            return null;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", provider.getChatModel());
        body.put("messages", List.of(
                Map.of("role", "system", "content", SYSTEM_PROMPT),
                Map.of("role", "user", "content", question)));
        body.put("temperature", 0);
        body.put("max_tokens", 80);
        body.put("stream", false);
        // DeepSeek 默认可能开思考，改写任务不需要推理，显式关闭省 token
        if (provider.getBaseUrl() != null && provider.getBaseUrl().toLowerCase(Locale.ROOT).contains("deepseek")) {
            body.put("thinking", Map.of("type", "disabled"));
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create(AiRequestFactory.chatUrl(AiApiType.CHAT_COMPLETIONS, provider.getBaseUrl())))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("查询改写失败: status={}", response.statusCode());
                return null;
            }
            String rewritten = parseContent(response.body());
            if (rewritten == null || rewritten.equals(question.trim())) {
                return null;
            }
            // 不打印原文：问题里可能含学生姓名等个人信息，只记长度
            log.debug("查询改写完成: 原文 {} 字 -> 检索式 {} 字", question.length(), rewritten.length());
            return rewritten;
        } catch (Exception e) {
            log.warn("查询改写异常，使用原问题检索: {}", e.toString());
            return null;
        }
    }

    /** 取 choices[0].message.content 并清理引号/换行/前缀 */
    @SuppressWarnings("unchecked")
    private String parseContent(String json) {
        try {
            Map<String, Object> root = objectMapper.readValue(json, Map.class);
            Object choices = root.get("choices");
            if (!(choices instanceof List<?> list) || list.isEmpty()) {
                return null;
            }
            Object first = list.get(0);
            if (!(first instanceof Map<?, ?> choice)) {
                return null;
            }
            Object message = choice.get("message");
            if (!(message instanceof Map<?, ?> msg)) {
                return null;
            }
            Object content = msg.get("content");
            if (content == null) {
                return null;
            }
            String text = String.valueOf(content)
                    .replaceAll("[\r\n]+", " ")
                    .replaceAll("^[\"'“”「」]+|[\"'“”「」]+$", "")
                    .replaceFirst("^(改写|检索式|查询)[:：]\\s*", "")
                    .trim();
            if (text.isEmpty()) {
                return null;
            }
            return text.length() > MAX_REWRITE_LENGTH ? text.substring(0, MAX_REWRITE_LENGTH) : text;
        } catch (Exception e) {
            return null;
        }
    }
}
