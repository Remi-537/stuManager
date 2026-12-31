package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@SaCheckLogin
@RequestMapping("/ai/chat/speech")
public class AiChatSpeechController {
    private final AiProviderService providers;
    private final AiSecretCodec secrets;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public AiChatSpeechController(AiProviderService providers, AiSecretCodec secrets, ObjectMapper json) {
        this.providers = providers;
        this.secrets = secrets;
        this.json = json;
    }

    @PostMapping("/asr")
    public Result<String> transcribe(@RequestParam MultipartFile file, @RequestParam(required = false) Long providerId)
            throws IOException {
        if (file.isEmpty() || file.getSize() > 8 * 1024 * 1024) throw new BusinessException("录音须小于 8 MB");
        String boundary = UUID.randomUUID().toString();
        var body = HttpRequest.BodyPublishers.concat(
                HttpRequest.BodyPublishers.ofString("--" + boundary
                        + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"recording.wav\""
                        + "\r\nContent-Type: audio/wav\r\n\r\n", StandardCharsets.UTF_8),
                HttpRequest.BodyPublishers.ofByteArray(file.getBytes()),
                HttpRequest.BodyPublishers.ofString("\r\n--" + boundary + "--\r\n"));
        try (InputStream result = upstream(providerId, "asr", "multipart/form-data; boundary=" + boundary, body)) {
            var response = json.readTree(result);
            String text = response.path("text").stringValue();
            if (text == null) throw new BusinessException("语音服务未返回识别结果");
            return Result.success(text);
        }
    }

    public record SpeechRequest(Long providerId, String text, String voice) {}

    @PostMapping("/tts")
    public Result<String> synthesize(@RequestBody SpeechRequest request) throws IOException {
        if (request.text() == null || request.text().isBlank() || request.text().length() > 24_000
                || request.voice() == null || !Set.of("stella", "tide").contains(request.voice()))
            throw new BusinessException("朗读文本或音色无效");
        var body = HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of(
                "text", request.text(), "voice_id", request.voice(), "format", "pcm", "filter_markdown", true)));
        try (InputStream audio = upstream(request.providerId(), "tts", "application/json", body)) {
            int limit = 8 * 1024 * 1024;
            byte[] pcm = audio.readNBytes(limit + 1);
            if (pcm.length > limit) throw new BusinessException("朗读音频过长，请选取更短的回答");
            return Result.success(Base64.getEncoder().encodeToString(pcm));
        }
    }

    private InputStream upstream(Long providerId, String operation, String contentType,
                                 HttpRequest.BodyPublisher body) {
        var provider = providers.requireUsable(providerId);
        URI base = URI.create(provider.getBaseUrl());
        if (!"https".equalsIgnoreCase(base.getScheme()) || !"api.deepseek.com".equalsIgnoreCase(base.getHost()))
            throw new BusinessException("当前模型未配置 DeepSeek 语音服务");
        String key = secrets.decode(provider.getApiKey());
        if (key == null || key.isBlank()) throw new BusinessException("语音服务密钥未配置");
        var request = HttpRequest.newBuilder(URI.create("https://api.deepseek.com/v1/tools/" + operation))
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", contentType)
                .timeout(Duration.ofSeconds(65))
                .POST(body).build();
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() == 200) return response.body();
            response.body().close();
            throw new BusinessException("语音服务暂不可用（HTTP " + response.statusCode() + "）");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("语音请求已取消");
        } catch (IOException e) {
            throw new BusinessException("语音服务连接失败，请稍后重试");
        }
    }
}
