package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** 聊天临时附件：绑定上传人和模型，在同一会话内供多轮问答引用，不进入知识库。 */
@Service
public class AiChatAttachmentService {
    private static final Logger log = LoggerFactory.getLogger(AiChatAttachmentService.class);
    private static final long MAX_BYTES = 10 * 1024 * 1024, TTL = 30 * 60 * 1000;
    private static final Set<String> TEXT = Set.of("txt", "md", "markdown", "csv", "json", "xlsx", "xls");
    private static final Set<String> DOCUMENT = Set.of("pdf", "doc", "docx");
    private static final Set<String> IMAGE = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "tif", "tiff");
    private final AiProviderService providers;
    private final AiSecretCodec secrets;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, Attachment> files = new LinkedHashMap<>();
    private final Map<Long, Integer> uploading = new HashMap<>();

    public AiChatAttachmentService(AiProviderService providers, AiSecretCodec secrets) {
        this.providers = providers;
        this.secrets = secrets;
    }

    public record Uploaded(String id, String name, long size) {}

    /** 只保存远端引用及清理所需的配置快照，不保存文件内容。 */
    public record Attachment(String id, long owner, Long providerId, String baseUrl, String apiKey,
                             String model, String remoteId, String name, boolean image, String conversationId, long expiresAt, long remoteExpiresAt) {}

    public Uploaded upload(long owner, Long providerId, MultipartFile file) {
        AiProvider provider = providers.requireUsable(providerId);
        requireSupported(provider);
        String name = Objects.toString(file.getOriginalFilename(), "附件").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!TEXT.contains(ext) && !DOCUMENT.contains(ext) && !IMAGE.contains(ext))
            throw new BusinessException("支持 Excel、Word、Markdown、PDF、文本和常见图片格式");
        if (name.getBytes(StandardCharsets.UTF_8).length > 512 || name.contains("\r") || name.contains("\n") || name.contains("\""))
            throw new BusinessException("附件文件名不合法或过长");
        if (file.isEmpty() || file.getSize() > MAX_BYTES)
            throw new BusinessException("附件不能为空，单个附件不超过 10MB");
        reserve(owner);
        long started = System.currentTimeMillis();
        try {
            String purpose = DOCUMENT.contains(ext) || Set.of("bmp", "tif", "tiff").contains(ext)
                    ? "rich_layout_recognition" : "user_data";
            String boundary = "ai-" + UUID.randomUUID();
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            // 官方要求 purpose 必须在 file 字段之前；设置远端有效期，兜底处理断网或进程退出。
            for (var field : List.of(Map.entry("purpose", purpose), Map.entry("expires_after[anchor]", "created_at"),
                    Map.entry("expires_after[seconds]", "3600"))) {
                body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey()
                        + "\"\r\n\r\n" + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
            body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                    + name + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            try (InputStream input = file.getInputStream()) {
                byte[] bytes = input.readNBytes((int) MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new BusinessException("单个附件不超过 10MB");
                body.write(bytes);
            }
            body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            HttpRequest request = request(provider.getBaseUrl(), provider.getApiKey(), "")
                    .timeout(Duration.ofSeconds(150))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            byte[] bytes;
            try (InputStream input = response.body()) { bytes = input.readNBytes(65537); }
            if (response.statusCode() / 100 != 2) throw new BusinessException(uploadError(response.statusCode()));
            if (bytes.length > 65536) throw new BusinessException("附件服务返回异常，请稍后重试");
            Object result = json.readValue(bytes, Object.class);
            Object remoteId = result instanceof Map<?, ?> map ? map.get("id") : null;
            if (!(remoteId instanceof String id) || !id.matches("[A-Za-z0-9_-]{1,200}"))
                throw new BusinessException("附件服务未返回有效文件标识");
            Attachment item = new Attachment(UUID.randomUUID().toString(), owner, provider.getId(),
                    provider.getBaseUrl(), provider.getApiKey(), provider.getChatModel(), id, name,
                    Set.of("jpg", "jpeg", "png", "gif", "webp").contains(ext),
                    null, System.currentTimeMillis() + TTL,
                    result instanceof Map<?, ?> map && map.get("expires_at") instanceof Number expiry
                            ? expiry.longValue() * 1000 : started + Duration.ofHours(1).toMillis());
            synchronized (this) { files.put(item.id(), item); }
            return new Uploaded(item.id(), name, file.getSize());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("附件上传已取消");
        } catch (tools.jackson.core.JacksonException e) {
            throw new BusinessException("附件服务响应格式异常，请稍后重试");
        } catch (IOException e) {
            throw new BusinessException("附件上传或解析失败，请稍后重试");
        } finally {
            synchronized (this) {
                uploading.computeIfPresent(owner, (key, count) -> count == 1 ? null : count - 1);
            }
        }
    }

    private synchronized void reserve(long owner) {
        long count = files.values().stream().filter(item -> item.owner() == owner && item.conversationId() == null).count();
        if (count + uploading.getOrDefault(owner, 0) >= 5)
            throw new BusinessException("最多保留 5 个待用附件，请先移除不需要的附件");
        int inFlight = uploading.values().stream().mapToInt(Integer::intValue).sum();
        if (inFlight >= 8 || files.size() + inFlight >= 128)
            throw new BusinessException("附件服务繁忙，请稍后重试");
        uploading.merge(owner, 1, Integer::sum);
    }

    /** 先验证整组再绑定；旧附件自动复用，不允许跨用户、跨会话或跨模型使用。 */
    public List<Attachment> bind(long owner, String conversationId, AiProvider provider, List<String> ids) {
        return bind(owner, conversationId, provider, ids, true);
    }

    public synchronized List<Attachment> bind(
            long owner, String conversationId, AiProvider provider, List<String> ids, boolean reuseBound) {
        List<String> requested = ids == null ? List.of() : ids;
        if (requested.size() > 5 || new HashSet<>(requested).size() != requested.size())
            throw new BusinessException("附件数量超限或存在重复附件");
        Map<String, Attachment> selected = new LinkedHashMap<>();
        if (reuseBound) {
            files.values().stream()
                    .filter(item -> item.owner() == owner && conversationId.equals(item.conversationId()))
                    .forEach(item -> selected.put(item.id(), item));
        }
        for (String id : requested) {
            Attachment item = files.get(id);
            if (item == null || item.owner() != owner)
                throw new BusinessException("附件已失效或不属于当前用户，请重新上传");
            if (item.conversationId() != null && !conversationId.equals(item.conversationId()))
                throw new BusinessException("附件已属于其他会话，请在当前会话重新上传");
            selected.put(id, item);
        }
        if (selected.isEmpty()) return List.of();
        requireSupported(provider);
        if (selected.size() > 5) throw new BusinessException("每个会话最多使用 5 个附件，请先移除不需要的附件");
        long now = System.currentTimeMillis();
        for (Attachment item : selected.values()) {
            if (item.remoteExpiresAt() <= now || item.conversationId() == null && item.expiresAt() <= now)
                throw new BusinessException(item.conversationId() == null
                        ? "附件已失效，请移除后重新上传" : "会话附件已失效，请新建对话后重新上传");
            if (!Objects.equals(item.providerId(), provider.getId())
                    || !Objects.equals(item.baseUrl(), provider.getBaseUrl())
                    || !Objects.equals(item.apiKey(), provider.getApiKey())
                    || !Objects.equals(item.model(), provider.getChatModel()))
                throw new BusinessException("附件对应的模型配置已变更，请移除附件后重新上传或新建对话");
        }
        List<Attachment> attached = selected.values().stream().map(item -> new Attachment(
                item.id(), item.owner(), item.providerId(), item.baseUrl(), item.apiKey(), item.model(),
                item.remoteId(), item.name(), item.image(), conversationId, item.expiresAt(), item.remoteExpiresAt())).toList();
        attached.forEach(item -> files.put(item.id(), item));
        return attached;
    }

    /** 与会话删除、过期及权限重置一起释放，不在每轮问答结束时删除。 */
    public void releaseConversation(long owner, String conversationId) {
        List<Attachment> attached;
        synchronized (this) {
            attached = files.values().stream()
                    .filter(item -> item.owner() == owner && conversationId.equals(item.conversationId())).toList();
            attached.forEach(item -> files.remove(item.id()));
        }
        cleanup(attached);
    }

    public void remove(long owner, String id) {
        Attachment item;
        synchronized (this) {
            item = files.get(id);
            if (item == null) return;
            if (item.owner() != owner) throw new BusinessException("无权移除此附件");
            files.remove(id);
        }
        cleanup(List.of(item));
    }

    /** 远端删除不阻塞流式问答；删除失败时由上传时设置的一小时有效期兜底。 */
    private void cleanup(List<Attachment> items) {
        for (Attachment item : items) {
            try {
                client.sendAsync(request(item.baseUrl(), item.apiKey(), "/" + item.remoteId())
                                .timeout(Duration.ofSeconds(10)).DELETE().build(), HttpResponse.BodyHandlers.discarding())
                        .whenComplete((response, error) -> {
                            if (error != null || response.statusCode() / 100 != 2 && response.statusCode() != 404)
                                log.warn("聊天附件远端清理未完成，将由文件有效期自动清理");
                        });
            } catch (RuntimeException e) {
                log.warn("聊天附件清理请求未发出，将由文件有效期自动清理");
            }
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void expire() {
        List<Attachment> expired;
        synchronized (this) {
            // 已绑定的过期引用保留到会话清理，以便追问时明确报错而不是静默忽略。
            expired = files.values().stream().filter(item -> item.conversationId() == null
                    && (item.expiresAt() <= System.currentTimeMillis() || item.remoteExpiresAt() <= System.currentTimeMillis())).toList();
            expired.forEach(item -> files.remove(item.id()));
        }
        cleanup(expired);
    }

    @PreDestroy
    public void shutdown() {
        List<Attachment> items;
        synchronized (this) { items = List.copyOf(files.values()); files.clear(); }
        cleanup(items);
    }

    /** 使用兼容协议的文件引用格式，不再按模型名称设置白名单。 */
    private void requireSupported(AiProvider provider) {
        if (AiApiType.of(provider.getApiType()) == AiApiType.DASHSCOPE)
            throw new BusinessException("附件读取使用 Chat Completions 或 Responses 兼容接口，暂不支持 DashScope 原生文件协议");
    }

    public Map<String, Object> userMessage(AiApiType type, String question, List<Attachment> items) {
        if (items.isEmpty()) return Map.of("role", "user", "content", question);
        List<Map<String, Object>> content = new ArrayList<>();
        content.add(Map.of("type", type == AiApiType.RESPONSES ? "input_text" : "text", "text", question));
        for (Attachment item : items)
            content.add(Map.of("type", type == AiApiType.RESPONSES ? (item.image() ? "input_image" : "input_file") : "file", "file_id", item.remoteId()));
        return Map.of("role", "user", "content", content);
    }

    private HttpRequest.Builder request(String base, String apiKey, String suffix) {
        return HttpRequest.newBuilder(URI.create(base.replaceAll("/+$", "") + "/files" + suffix))
                .header("Authorization", "Bearer " + secrets.decode(apiKey));
    }

    private String uploadError(int status) {
        return switch (status) {
            case 400 -> "附件无法解析、格式不支持或文件已加密，请检查文件";
            case 401, 403 -> "附件服务鉴权失败，请联系管理员检查模型密钥与权限";
            case 413 -> "附件超过模型服务允许的大小";
            case 429 -> "附件解析请求过多，请稍后重试";
            case 408, 504 -> "附件上传或解析超时，请缩小文件后重试";
            default -> "附件服务暂不可用，请稍后重试";
        };
    }
}
