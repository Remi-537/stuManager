package com.kk.stumanager.modules.ai.tool;

import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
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

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 通用工具：当前时间 + 联网搜索。
 *
 * 【为什么需要时间工具】模型自身不知道"今天"是哪天，回答"今天有哪些请假"必然出错；
 * 因此既提供 get_current_time，又在系统提示词里直接注入当前时间（双保险）。
 *
 * 【联网搜索】调用 DeepSeek 官方 Search API（POST {baseUrl}/v1/tools/search），
 * 复用默认聊天模型的 Key；默认聊天模型不可用时不向模型暴露该工具，
 * 避免"承诺了却查不了"。结果只回标题/链接/摘要，不抓正文。
 */
@Component
public class AiCommonToolService {

    private static final Logger log = LoggerFactory.getLogger(AiCommonToolService.class);

    public static final String TOOL_TIME = "get_current_time";
    public static final String TOOL_WEB_SEARCH = "web_search";

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.CHINA);

    private static final int MAX_QUERY_LENGTH = 200;

    private final boolean webEnabled;

    private final int maxResults;

    private final int timeoutMs;

    private final AiProviderService providerService;

    private final AiSecretCodec secretCodec;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public AiCommonToolService(@Value("${app.ai.web-search.enabled:true}") boolean webEnabled,
                               @Value("${app.ai.web-search.max-results:5}") int maxResults,
                               @Value("${app.ai.web-search.timeout-ms:15000}") int timeoutMs,
                               AiProviderService providerService,
                               AiSecretCodec secretCodec) {
        this.webEnabled = webEnabled;
        this.maxResults = Math.max(1, Math.min(8, maxResults));
        this.timeoutMs = Math.max(3000, timeoutMs);
        this.providerService = providerService;
        this.secretCodec = secretCodec;
    }

    /** 工具定义：时间始终提供；联网搜索仅在配置了 Key 时才暴露 */
    public List<Map<String, Object>> definitions() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(timeDefinition());
        if (webSearchReady()) {
            tools.add(webSearchDefinition());
        }
        return tools;
    }

    public AiToolResult execute(String name, String argumentsJson) {
        if (TOOL_TIME.equals(name)) {
            return currentTime();
        }
        if (TOOL_WEB_SEARCH.equals(name)) {
            return webSearch(argumentsJson);
        }
        return new AiToolResult(name, "未知工具", "{\"error\":\"unsupported tool\"}");
    }

    /** 当前时间（北京时间），同时给出 ISO 与中文可读串 */
    private AiToolResult currentTime() {
        ZonedDateTime now = ZonedDateTime.now(ZONE);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("iso", now.withNano(0).toString());
        result.put("date", now.toLocalDate().toString());
        result.put("time", now.toLocalTime().withNano(0).toString());
        result.put("weekday", now.format(WEEKDAY));
        result.put("timezone", "Asia/Shanghai");
        result.put("text", now.format(DATE_TIME) + " " + now.format(WEEKDAY));
        return new AiToolResult("查询当前时间",
                now.format(DATE_TIME) + " " + now.format(WEEKDAY),
                writeJson(result));
    }

    /** 联网搜索：只取标题/链接/摘要 */
    private AiToolResult webSearch(String argumentsJson) {
        Map<String, Object> args = parseArgs(argumentsJson);
        String query = text(args.get("query"));
        if (query == null) {
            return new AiToolResult("联网搜索", "缺少查询词", "{\"error\":\"query 不能为空\"}");
        }
        String trimmed = query.length() > MAX_QUERY_LENGTH ? query.substring(0, MAX_QUERY_LENGTH) : query;
        return deepseekSearch(trimmed);
    }

    /**
     * DeepSeek 官方 Search API：POST {baseUrl}/v1/tools/search。
     *
     * 与聊天接口共用同一把 Bearer Key；返回的 results[].summary 是写给模型读的长摘要，
     * 比 snippet 信息量更大，优先使用。按请求次数计费（$0.75 / 千次），空结果不计费。
     */
    private AiToolResult deepseekSearch(String query) {
        String apiKey;
        String baseUrl;
        try {
            AiProvider provider = providerService.requireDefault();
            apiKey = secretCodec.decode(provider.getApiKey());
            baseUrl = provider.getBaseUrl();
        } catch (Exception e) {
            return new AiToolResult("联网搜索", "未配置模型",
                    "{\"error\":\"未配置可用的 DeepSeek 聊天模型，无法调用官方搜索\"}");
        }
        if (apiKey == null || apiKey.isBlank()) {
            return new AiToolResult("联网搜索", "未配置密钥",
                    "{\"error\":\"DeepSeek Key 未配置，无法调用官方搜索\"}");
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", query);
        body.put("count", maxResults);
        body.put("need_content", false);
        return executeSearch(query, resolveDeepSeekEndpoint(baseUrl), apiKey, body);
    }

    /** 统一的搜索请求与结果整理 */
    private AiToolResult executeSearch(String query, String endpoint, String apiKey, Map<String, Object> body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() != 200) {
                log.warn("联网搜索失败: status={}", response.statusCode());
                String hint = switch (response.statusCode()) {
                    case 401, 403 -> "联网搜索服务未授权，请联系管理员检查配置";
                    case 402 -> "联网搜索服务余额不足，请联系管理员";
                    case 429 -> "联网搜索请求过多，请稍后再试";
                    default -> "联网搜索服务暂时不可用，请稍后再试";
                };
                return new AiToolResult("联网搜索", "搜索失败", writeJson(Map.of("error", hint)));
            }

            List<Map<String, Object>> items = parseSearchResults(response.body());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("query", query);
            result.put("results", items);
            result.put("note", "内容来自互联网搜索，可能不准确，回答时需提示用户核对来源");
            log.info("AI工具调用 tool={} query={} results={}", TOOL_WEB_SEARCH, query, items.size());
            return new AiToolResult("联网搜索",
                    items.isEmpty() ? "无结果" : items.size() + " 条",
                    writeJson(result));
        } catch (Exception e) {
            log.warn("联网搜索异常: error={}", e.toString());
            return new AiToolResult("联网搜索", "搜索失败", "{\"error\":\"联网搜索暂时不可用\"}");
        }
    }

    /** 兼容 DeepSeek 官方 Search 返回结构，统一成 {title,url,snippet} */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseSearchResults(String json) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            Map<String, Object> root = objectMapper.readValue(json, Map.class);
            Object results = root.get("results");
            if (!(results instanceof List<?> list)) {
                throw new IllegalArgumentException("搜索响应缺少results列表");
            }
            for (Object raw : list) {
                if (items.size() >= maxResults) {
                    break;
                }
                if (!(raw instanceof Map<?, ?>)) {
                    throw new IllegalArgumentException("搜索结果条目不是对象");
                }
                Map<String, Object> row = asMap(raw);
                String title = text(row.get("title"));
                if (title == null) {
                    title = text(row.get("name"));
                }
                String url = text(row.get("url"));
                // summary 是给模型读的长摘要（约 600~800 字），优先；snippet 面向 UI；content 需 need_content
                String snippet = text(row.get("summary"));
                if (snippet == null) {
                    snippet = text(row.get("snippet"));
                }
                if (snippet == null) {
                    snippet = text(row.get("content"));
                }
                if (title == null && url == null) {
                    throw new IllegalArgumentException("搜索结果条目缺少标题和地址");
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("title", title == null ? "" : stripHtml(title));
                item.put("url", url == null ? "" : url);
                item.put("snippet", snippet == null ? "" : shorten(stripHtml(snippet)));
                String date = text(row.get("date"));
                if (date != null) {
                    item.put("date", date);
                }
                String site = text(row.get("site_name"));
                if (site != null) {
                    item.put("site", site);
                }
                items.add(item);
            }
        } catch (Exception e) {
            throw new IllegalStateException("联网搜索结果格式异常", e);
        }
        return items;
    }

    /** DeepSeek 官方搜索地址：兼容 baseUrl 是否已带 /v1 */
    private String resolveDeepSeekEndpoint(String baseUrl) {
        String base = (baseUrl == null || baseUrl.isBlank()) ? "https://api.deepseek.com" : baseUrl.trim();
        base = base.replaceAll("/+$", "");
        return base.endsWith("/v1") ? base + "/tools/search" : base + "/v1/tools/search";
    }

    private boolean webSearchReady() {
        if (!webEnabled) {
            return false;
        }
        // 官方搜索复用聊天模型 Key：默认聊天模型不可用就不暴露工具
        try {
            AiProvider provider = providerService.requireDefault();
            String key = secretCodec.decode(provider.getApiKey());
            return key != null && !key.isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // 工具定义
    // ------------------------------------------------------------------

    private Map<String, Object> timeDefinition() {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", Map.of());
        parameters.put("required", List.of());
        return functionDefinition(TOOL_TIME,
                "查询服务器当前时间（北京时间）。用户问「今天/本周/现在」时先调用它，不要凭猜测回答。",
                parameters);
    }

    private Map<String, Object> webSearchDefinition() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("query", Map.of(
                "type", "string",
                "description", "搜索关键词，尽量具体（含年份、机构名等）"));
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", List.of("query"));
        return functionDefinition(TOOL_WEB_SEARCH,
                "联网搜索公开网页。用于查询校外政策、时事、公开资料等；结果来自互联网，回答时需注明来源并提醒核对。"
                        + "不得用于查询学生个人信息。",
                parameters);
    }

    private Map<String, Object> functionDefinition(String name, String description, Map<String, Object> parameters) {
        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", name);
        function.put("description", description);
        function.put("parameters", parameters);
        return Map.of("type", "function", "function", function);
    }

    // ------------------------------------------------------------------
    // 工具方法
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArgs(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static String stripHtml(String value) {
        return value.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }

    private static String shorten(String value) {
        return value.length() > 300 ? value.substring(0, 300) + "…" : value;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
