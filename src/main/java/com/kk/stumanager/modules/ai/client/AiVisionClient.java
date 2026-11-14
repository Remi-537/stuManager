package com.kk.stumanager.modules.ai.client;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.support.AiRequestFactory;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 视觉识别客户端：把截图（base64 data URL）发给 OpenAI 兼容的多模态接口，取回文本。
 *
 * 【为什么只走 Chat Completions】视觉输入是各协议差异最大的部分，
 * 本项目只在已验证的 OpenAI 兼容结构上启用：content 用数组，
 * 图片项为 {"type":"image_url","image_url":{"url":"data:image/jpeg;base64,...","detail":"high"}}。
 * 未验证的 Responses / DashScope 结构不猜测，避免"请求发出去了但模型不认图"。
 *
 * 【非流式】截图识别是一次性任务，等完整 JSON 比逐 token 拼接简单可靠，stream=false。
 *
 * 【推理内容兜底】部分 DeepSeek 视觉模型会先把内容写进 reasoning_content，
 * 此时 content 为空；取不到 content 时回退到 reasoning_content，避免"明明识别成功却当失败"。
 */
@Component
public class AiVisionClient {

    private static final Logger log = LoggerFactory.getLogger(AiVisionClient.class);

    /** 单张截图上限：与上传白名单/大小限制对齐，再大 base64 会把请求体撑爆 */
    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final AiSecretCodec secretCodec;

    public AiVisionClient(AiSecretCodec secretCodec) {
        this.secretCodec = secretCodec;
    }

    /**
     * 识别图片内容。
     *
     * @param provider    视觉模型配置（visionModel / baseUrl / apiKey 均已校验齐全）
     * @param image       图片字节
     * @param contentType MIME 类型（如 image/png）
     * @param prompt      识别提示词（要求模型只返回 JSON）
     * @return 模型输出的原始文本（调用方负责解析与校验）
     */
    public String recognize(AiProvider provider, byte[] image, String contentType, String prompt) {
        if (image == null || image.length == 0) {
            throw new BusinessException("截图内容为空");
        }
        if (image.length > MAX_IMAGE_BYTES) {
            throw new BusinessException("截图超过大小限制，无法识别");
        }
        String baseUrl = provider.getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new BusinessException("视觉模型未配置接口基址");
        }
        String model = provider.getVisionModel();
        if (model == null || model.isBlank()) {
            throw new BusinessException("视觉模型未配置模型名");
        }
        String apiKey = secretCodec.decode(provider.getApiKey());
        String url = AiRequestFactory.chatUrl(AiApiType.CHAT_COMPLETIONS, baseUrl);

        Map<String, Object> body = requestBody(model.trim(), image, contentType, prompt);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("视觉识别被中断，请稍后重试");
        } catch (Exception e) {
            log.warn("视觉识别请求失败: url={}", url, e);
            throw new BusinessException("视觉识别服务连接失败，请检查接口基址与网络");
        }

        if (response.statusCode() != 200) {
            log.warn("视觉识别返回异常状态: url={} status={} body={}", url, response.statusCode(), brief(response.body()));
            throw new BusinessException("视觉识别失败（HTTP " + response.statusCode() + "）：" + brief(response.body()));
        }
        return extractContent(response.body());
    }

    /** 组装多模态请求体：文本提示 + 图片 data URL，一次性非流式返回。 */
    private Map<String, Object> requestBody(String model, byte[] image, String contentType, String prompt) {
        String mime = contentType == null || contentType.isBlank() ? "image/jpeg" : contentType.trim();
        String dataUrl = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(image);

        Map<String, Object> imageUrl = new LinkedHashMap<>();
        imageUrl.put("url", dataUrl);
        imageUrl.put("detail", "high");

        Map<String, Object> textPart = new LinkedHashMap<>();
        textPart.put("type", "text");
        textPart.put("text", prompt);

        Map<String, Object> imagePart = new LinkedHashMap<>();
        imagePart.put("type", "image_url");
        imagePart.put("image_url", imageUrl);

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "user");
        message.put("content", List.of(textPart, imagePart));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(message));
        body.put("stream", false);
        body.put("temperature", 0);
        return body;
    }

    /** 从 OpenAI 兼容响应里取文本：优先 message.content，空则回退 reasoning_content。 */
    @SuppressWarnings("unchecked")
    private String extractContent(String json) {
        Map<String, Object> root;
        try {
            root = objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            throw new BusinessException("视觉识别返回格式无法解析");
        }
        Object choicesObj = root.get("choices");
        if (!(choicesObj instanceof List<?> choices) || choices.isEmpty()) {
            throw new BusinessException("视觉识别返回为空：" + brief(json));
        }
        Object first = choices.get(0);
        if (!(first instanceof Map<?, ?> choice)) {
            throw new BusinessException("视觉识别返回格式无法解析");
        }
        Object messageObj = choice.get("message");
        if (!(messageObj instanceof Map<?, ?> message)) {
            throw new BusinessException("视觉识别返回缺少 message");
        }
        String content = textOf(message.get("content"));
        if (content.isBlank()) {
            content = textOf(message.get("reasoning_content"));
        }
        if (content.isBlank()) {
            throw new BusinessException("视觉识别未返回内容，请稍后重试");
        }
        return content;
    }

    /** content 既可能是字符串，也可能是分段数组（部分服务对多模态回包也分段）。 */
    private String textOf(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof String text) {
            return text;
        }
        if (value instanceof List<?> parts) {
            StringBuilder sb = new StringBuilder();
            for (Object part : parts) {
                if (part instanceof Map<?, ?> map) {
                    Object text = map.get("text");
                    if (text != null) {
                        sb.append(text);
                    }
                } else if (part instanceof String text) {
                    sb.append(text);
                }
            }
            return sb.toString();
        }
        return String.valueOf(value);
    }

    /** 错误信息截断：上游 HTML/长 JSON 压成一句可展示的话 */
    private static String brief(String text) {
        if (text == null) {
            return "";
        }
        String value = text.replaceAll("\\s+", " ").trim();
        return value.length() > 200 ? value.substring(0, 200) + "…" : value;
    }
}