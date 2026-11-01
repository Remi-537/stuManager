package com.kk.stumanager.modules.ai.client;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.entity.AiProvider;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 向量化客户端：调用阿里百炼的 OpenAI 兼容 Embedding 接口。
 *
 * 【为什么只依赖 JDK HttpClient】项目是 Spring MVC（非 WebFlux），
 * JDK 17 自带的 HttpClient 已能满足同步调用，不额外引 WebClient / SDK，减少版本冲突面。
 *
 * 【批量上限】text-embedding-v4 单次最多 10 条输入，因此按 10 条一批切分调用。
 */
@Component
public class AiEmbeddingClient {

    private static final Logger log = LoggerFactory.getLogger(AiEmbeddingClient.class);

    /** 百炼 Embedding 单请求行数上限（v4 为 10） */
    private static final int BATCH_SIZE = 10;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final AiSecretCodec secretCodec;

    public AiEmbeddingClient(AiSecretCodec secretCodec) {
        this.secretCodec = secretCodec;
    }

    /**
     * 批量向量化。
     *
     * @return 与入参等长的向量列表（顺序严格对齐，调用方按索引回填）
     * @throws BusinessException 任何一次调用失败都抛出，由上层决定"整篇失败"还是"降级关键词"
     */
    public List<float[]> embed(AiProvider provider, List<String> texts, Integer dimensions) {
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (int from = 0; from < texts.size(); from += BATCH_SIZE) {
            int to = Math.min(texts.size(), from + BATCH_SIZE);
            vectors.addAll(embedBatch(provider, texts.subList(from, to), dimensions));
        }
        return vectors;
    }

    private List<float[]> embedBatch(AiProvider provider, List<String> texts, Integer dimensions) {
        String url = AiRequestFactory.embeddingUrl(provider.getEmbeddingBaseUrl());
        String apiKey = secretCodec.decode(provider.getEmbeddingApiKey());
        Map<String, Object> body = AiRequestFactory.embeddingBody(provider.getEmbeddingModel(), texts, dimensions);

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.warn("向量化请求失败: url={}", url, e);
            throw new BusinessException("向量化服务连接失败，请检查向量接口基址与网络");
        }

        if (response.statusCode() != 200) {
            throw new BusinessException("向量化失败（HTTP " + response.statusCode() + "）：" + brief(response.body()));
        }

        return parseVectors(response.body(), texts.size());
    }

    @SuppressWarnings("unchecked")
    private List<float[]> parseVectors(String json, int expected) {
        Map<String, Object> body;
        try {
            body = objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            throw new BusinessException("向量化返回格式无法解析");
        }
        Object data = body.get("data");
        if (!(data instanceof List<?> list) || list.isEmpty()) {
            throw new BusinessException("向量化返回为空：" + brief(json));
        }
        // 按 index 归位：部分服务会乱序返回
        float[][] ordered = new float[expected][];
        for (Object item : list) {
            Map<String, Object> row = (Map<String, Object>) item;
            int index = row.get("index") == null ? 0 : Integer.parseInt(String.valueOf(row.get("index")));
            Object embedding = row.get("embedding");
            if (!(embedding instanceof List<?> values)) {
                continue;
            }
            float[] vector = new float[values.size()];
            for (int i = 0; i < values.size(); i++) {
                vector[i] = Float.parseFloat(String.valueOf(values.get(i)));
            }
            if (index >= 0 && index < expected) {
                ordered[index] = vector;
            }
        }
        List<float[]> result = new ArrayList<>(expected);
        for (float[] vector : ordered) {
            if (vector == null) {
                throw new BusinessException("向量化返回条数与请求不一致");
            }
            result.add(vector);
        }
        return result;
    }

    /** 错误信息截断：把上游 HTML/长 JSON 压成一句可展示的话 */
    private static String brief(String text) {
        if (text == null) {
            return "";
        }
        String value = text.replaceAll("\\s+", " ").trim();
        return value.length() > 160 ? value.substring(0, 160) + "…" : value;
    }
}
