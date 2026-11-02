package com.kk.stumanager.modules.ai.service.impl;

import com.kk.stumanager.modules.ai.dto.AiChatDTO;
import com.kk.stumanager.modules.ai.dto.AiMessageDTO;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.enums.AiThinkingLevel;
import com.kk.stumanager.modules.ai.service.AiChatService;
import com.kk.stumanager.modules.ai.service.AiKnowledgeService;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiRequestFactory;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import com.kk.stumanager.modules.ai.support.AiStreamParser;
import com.kk.stumanager.modules.ai.support.AiToolCallParser;
import com.kk.stumanager.modules.ai.tool.AiToolContext;
import com.kk.stumanager.modules.ai.tool.AiToolRegistry;
import com.kk.stumanager.modules.ai.tool.AiToolResult;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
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
import java.util.Optional;

/**
 * 流式对话实现（含只读工具调用）。
 *
 * 【线程模型】Controller 立刻返回 SseEmitter，上游调用放在 aiTaskExecutor：
 * 请求线程不被长时间流占住；登录身份（userId/roles）在请求线程解析后显式传入，
 * 因为 Sa-Token 的 ThreadLocal 不会跨线程传递。
 *
 * 【工具调用】只对 Chat Completions 启用（其余协议结构不同，未验证不放开）：
 *  流式分片里累积 tool_calls → 执行后端工具 → 把 tool 结果回喂模型继续生成，
 *  最多 3 轮，防止模型无限调用。
 *
 * 【事件契约】
 *   sources   {"items":[...]}
 *   reasoning {"text":"..."}
 *   content   {"text":"..."}
 *   tool      {"id":"...","name":"...","label":"...","status":"running|done","summary":"..."}
 *   done      {"providerName":"...","chatModel":"...","thinking":"high","sources":n}
 *   error     {"message":"..."}
 */
@Service
public class AiChatServiceImpl implements AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatServiceImpl.class);

    private static final long SSE_TIMEOUT_MS = 300_000L;

    private static final Duration UPSTREAM_TIMEOUT = Duration.ofSeconds(120);

    /** 历史消息上限：与前端一致，避免一次请求把上下文撑爆 */
    private static final int MAX_HISTORY = 20;

    /** 工具调用最大轮次：防止模型反复调用 */
    private static final int MAX_TOOL_ROUNDS = 3;

    private final AiProviderService providerService;
    private final AiKnowledgeService knowledgeService;
    private final AiToolRegistry toolRegistry;
    private final AiSecretCodec secretCodec;
    private final TaskExecutor executor;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public AiChatServiceImpl(AiProviderService providerService,
                             AiKnowledgeService knowledgeService,
                             AiToolRegistry toolRegistry,
                             AiSecretCodec secretCodec,
                             @Qualifier("aiTaskExecutor") TaskExecutor executor) {
        this.providerService = providerService;
        this.knowledgeService = knowledgeService;
        this.toolRegistry = toolRegistry;
        this.secretCodec = secretCodec;
        this.executor = executor;
    }

    @Override
    public SseEmitter stream(AiChatDTO dto, Long userId, List<String> roles) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> log.debug("SSE 连接异常: userId={}", userId, error));
        executor.execute(() -> doStream(dto, new AiToolContext(userId, roles), emitter));
        return emitter;
    }

    private void doStream(AiChatDTO dto, AiToolContext ctx, SseEmitter emitter) {
        try {
            AiProvider provider = providerService.requireUsable(dto.getProviderId());
            AiApiType apiType = AiApiType.of(provider.getApiType());
            AiThinkingLevel level = dto.getThinkingLevel() == null || dto.getThinkingLevel().isBlank()
                    ? AiThinkingLevel.of(provider.getDefaultThinking())
                    : AiThinkingLevel.of(dto.getThinkingLevel());

            List<AiChatSourceVO> sources = List.of();
            if (dto.getUseKnowledge() == null || dto.getUseKnowledge()) {
                sources = knowledgeService.retrieve(dto.getQuestion(), 3);
            }
            send(emitter, "sources", Map.of("items", sources));

            List<Map<String, Object>> messages = buildMessages(dto, sources);
            // 工具只对 Chat Completions 开放（DeepSeek 默认协议）
            List<Map<String, Object>> tools = apiType == AiApiType.CHAT_COMPLETIONS
                    ? toolRegistry.definitions()
                    : List.of();

            for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
                AiToolCallParser.Accumulator accumulator = new AiToolCallParser.Accumulator();
                boolean ok = streamOnce(provider, apiType, level, messages, tools, emitter, accumulator);
                if (!ok) {
                    return;
                }
                if (accumulator.isEmpty()) {
                    Map<String, Object> done = new LinkedHashMap<>();
                    done.put("providerName", provider.getProviderName());
                    done.put("chatModel", provider.getChatModel());
                    done.put("thinking", level.getCode());
                    done.put("sources", sources.size());
                    send(emitter, "done", done);
                    emitter.complete();
                    return;
                }
                if (round == MAX_TOOL_ROUNDS) {
                    sendError(emitter, "工具调用轮次过多，已停止");
                    return;
                }
                executeToolRound(accumulator.calls(), messages, ctx, emitter);
            }
        } catch (IOException e) {
            log.debug("SSE 客户端已断开: userId={}", ctx.userId());
            emitter.complete();
        } catch (Exception e) {
            log.warn("AI 对话失败: userId={}", ctx.userId(), e);
            sendError(emitter, brief(e.getMessage() == null ? "对话失败，请稍后重试" : e.getMessage()));
        }
    }

    /**
     * 一次上游流式调用：把正文/思考转发给前端，同时累积工具调用分片。
     *
     * @return false 表示已发送错误事件或连接断开，调用方应终止
     */
    private boolean streamOnce(AiProvider provider, AiApiType apiType, AiThinkingLevel level,
                               List<Map<String, Object>> messages, List<Map<String, Object>> tools,
                               SseEmitter emitter, AiToolCallParser.Accumulator accumulator)
            throws IOException, InterruptedException {
        Map<String, Object> body = AiRequestFactory.chatBody(apiType, provider.getChatModel(), messages, level, tools);
        String url = AiRequestFactory.chatUrl(apiType, provider.getBaseUrl());

        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(UPSTREAM_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer " + secretCodec.decode(provider.getApiKey()))
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8));
        if (apiType == AiApiType.DASHSCOPE) {
            builder.header("X-DashScope-SSE", "enable");
        }

        HttpResponse<InputStream> response =
                httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());

        if (response.statusCode() != 200) {
            String detail;
            try (InputStream errorStream = response.body()) {
                detail = readBrief(errorStream);
            } catch (Exception ignored) {
                detail = "";
            }
            sendError(emitter, "模型服务返回 HTTP " + response.statusCode() + "：" + brief(detail));
            return false;
        }

        // 逐行读取上游 SSE：收到一行就转发一行
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Optional<AiStreamParser.Event> parsed = AiStreamParser.parse(apiType, line);
                if (parsed.isPresent()) {
                    AiStreamParser.Event event = parsed.get();
                    if (event.kind() == AiStreamParser.Kind.DONE) {
                        return true;
                    }
                    if (event.kind() == AiStreamParser.Kind.ERROR) {
                        sendError(emitter, event.text());
                        return false;
                    }
                    sendText(emitter, event.kind() == AiStreamParser.Kind.REASONING ? "reasoning" : "content",
                            event.text());
                }
                // 同一行可能既是普通分片又是工具分片，独立解析一次（非 Chat 协议返回空）
                AiToolCallParser.parse(apiType, line).ifPresent(accumulator::accept);
            }
        }
        return true;
    }

    /** 执行本轮全部工具调用，并把结果作为 tool 消息回喂模型 */
    private void executeToolRound(List<AiToolCallParser.ToolCall> calls,
                                  List<Map<String, Object>> messages,
                                  AiToolContext ctx,
                                  SseEmitter emitter) throws IOException {
        List<Map<String, Object>> toolCalls = new ArrayList<>(calls.size());
        for (AiToolCallParser.ToolCall call : calls) {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", call.name());
            function.put("arguments", call.arguments());
            Map<String, Object> toolCall = new LinkedHashMap<>();
            toolCall.put("id", call.id());
            toolCall.put("type", "function");
            toolCall.put("function", function);
            toolCalls.add(toolCall);
        }
        Map<String, Object> assistant = new LinkedHashMap<>();
        assistant.put("role", "assistant");
        assistant.put("content", null);
        assistant.put("tool_calls", toolCalls);
        messages.add(assistant);

        for (AiToolCallParser.ToolCall call : calls) {
            sendToolEvent(emitter, call.id(), call.name(), "running", null);
            AiToolResult outcome = toolRegistry.execute(call.name(), call.arguments(), ctx);
            sendToolEvent(emitter, call.id(), call.name(), "done", outcome.summary());

            Map<String, Object> toolMessage = new LinkedHashMap<>();
            toolMessage.put("role", "tool");
            toolMessage.put("tool_call_id", call.id());
            toolMessage.put("content", outcome.json());
            messages.add(toolMessage);
        }
    }

    /** 组装消息：系统提示词（含参考资料与隐私约束） → 历史 → 当前问题 */
    private List<Map<String, Object>> buildMessages(AiChatDTO dto, List<AiChatSourceVO> sources) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(message("system", systemPrompt(sources)));

        int start = 0;
        List<AiMessageDTO> history = dto.getHistory();
        if (history != null && history.size() > MAX_HISTORY) {
            start = history.size() - MAX_HISTORY;
        }
        if (history != null) {
            for (int i = start; i < history.size(); i++) {
                AiMessageDTO item = history.get(i);
                String role = normalizeRole(item.getRole());
                if (role == null || item.getContent() == null || item.getContent().isBlank()) {
                    continue;
                }
                messages.add(message(role, item.getContent()));
            }
        }
        messages.add(message("user", dto.getQuestion().trim()));
        return messages;
    }

    private String systemPrompt(List<AiChatSourceVO> sources) {
        String now = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm EEEE", Locale.CHINA));
        StringBuilder prompt = new StringBuilder()
                .append("你是「学工管理系统」的智能助手，服务对象是学院教师与在校学生。\n")
                .append("当前时间：").append(now).append("（Asia/Shanghai）。用户提到「今天/本周/现在」时以此为准，\n")
                .append("必要时调用 get_current_time 复核，不要凭猜测回答。\n")
                .append("回答要求：\n")
                .append("1) 优先使用【参考资料】中的内容，并在引用处标注编号，如 [1]；\n")
            .append("2) 资料不足时明确说明「知识库中未找到相关内容」，再给出通用建议，不得编造制度条款与数字；\n")
                .append("3) 需要具体学生请假记录时，调用 query_leave_records 工具，不要凭记忆编造；\n")
                .append("4) 需要校外政策、时事等公开信息时可调用 web_search，回答时注明来源并提醒核对；\n")
                .append("5) 【隐私红线】只使用工具返回的字段：姓名、学号、班级、学院、请假类型、状态、时间、天数。\n")
                .append("   绝不输出或推测手机号、身份证号、住址、家庭情况等隐私数据；用户索要时明确拒绝，\n")
                .append("   并说明只能提供姓名、班级等非敏感信息；\n")
                .append("6) 【引用规范】结论后紧跟方括号编号标注来源，如 [1]，编号只能来自【参考资料】；\n")
                .append("   不得编造编号或制度名称，同一结论最多引 2 个来源；\n")
                .append("7) 【允许没检索到】若【参考资料】为空，或与问题无关，直接回答「知识库中未找到相关内容」，\n")
                .append("   不要用「根据规定/根据制度」开头硬编，也不要拿常识冒充分院制度；\n")
                .append("8) 使用简体中文，条理清晰；涉及流程时按步骤列出；表格用标准 Markdown 表格语法。\n");
        if (!sources.isEmpty()) {
            prompt.append("\n【参考资料】\n");
            for (int i = 0; i < sources.size(); i++) {
                AiChatSourceVO source = sources.get(i);
                prompt.append('[').append(i + 1).append("] 《").append(source.getDocName())
                        .append("》：").append(source.getSnippet()).append('\n');
            }
        }
        return prompt.toString();
    }

    private static String normalizeRole(String role) {
        if (role == null) {
            return null;
        }
        String value = role.trim().toLowerCase();
        return "user".equals(value) || "assistant".equals(value) ? value : null;
    }

    private static Map<String, Object> message(String role, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    /**
     * 结构化事件（sources / done / error）：JSON 负载。
     * 用 text/plain 规避 application/json 对字符串的二次编码。
     */
    private void send(SseEmitter emitter, String event, Object payload) throws IOException {
        emitter.send(SseEmitter.event()
                .name(event)
                .data(objectMapper.writeValueAsString(payload), MediaType.TEXT_PLAIN));
    }

    /** 增量事件（reasoning / content）：{"text":"..."}；换行由 JSON 转义，不破坏 SSE 帧 */
    private void sendText(SseEmitter emitter, String event, String text) throws IOException {
        if (text == null || text.isEmpty()) {
            return;
        }
        emitter.send(SseEmitter.event()
                .name(event)
                .data(objectMapper.writeValueAsString(Map.of("text", text)), MediaType.TEXT_PLAIN));
    }

    /** 工具调用过程事件：前端显示为一行可折叠的"查询请假记录" */
    private void sendToolEvent(SseEmitter emitter, String id, String name, String status, String summary)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id == null ? name : id);
        payload.put("name", name);
        payload.put("label", AiToolRegistry.labelOf(name));
        payload.put("status", status);
        payload.put("summary", summary == null ? "" : summary);
        send(emitter, "tool", payload);
    }

    private static String readBrief(InputStream body) throws IOException {
        byte[] buffer = new byte[1024];
        int read = body.read(buffer);
        return read <= 0 ? "" : new String(buffer, 0, read, StandardCharsets.UTF_8);
    }

    private void sendError(SseEmitter emitter, String message) {
        try {
            send(emitter, "error", Map.of("message", message));
            emitter.complete();
        } catch (Exception ignored) {
            emitter.complete();
        }
    }

    private static String brief(String text) {
        if (text == null) {
            return "";
        }
        String value = text.replaceAll("\\s+", " ").trim();
        return value.length() > 200 ? value.substring(0, 200) + "…" : value;
    }
}
