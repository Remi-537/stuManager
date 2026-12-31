package com.kk.stumanager.modules.ai.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.conversation.AiConversationStore;
import com.kk.stumanager.modules.ai.dto.AiChatDTO;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.*;
import com.kk.stumanager.modules.ai.security.*;
import com.kk.stumanager.modules.ai.service.*;
import com.kk.stumanager.modules.ai.support.*;
import com.kk.stumanager.modules.ai.tool.*;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;

import jakarta.annotation.PreDestroy;

import org.slf4j.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import tools.jackson.databind.ObjectMapper;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Server-owned history, explicit authorization, bounded read-only tools and immediate streaming.
 */
@Service
public class AiChatServiceImpl implements AiChatService {
    private static final Logger log = LoggerFactory.getLogger(AiChatServiceImpl.class);
    private static final int MAX_TOOL_ROUNDS = 4, MAX_TOOL_CALLS = 12, MAX_TEXT = 24000;
    private final AiProviderService providers;
    private final AiKnowledgeService knowledge;
    private final AiToolRegistry tools;
    private final AiSecretCodec secrets;
    private final AiAccessContextResolver access;
    private final AiConversationStore conversations;
    private final AiPromptFactory prompts;
    private final AiKnowledgePublicationService publication;
    private final TaskExecutor executor;
    private final AiChatAttachmentService attachments;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ScheduledExecutorService watchdog =
            Executors.newScheduledThreadPool(
                    2,
                    r -> {
                        Thread t = new Thread(r, "ai-chat-deadlines");
                        t.setDaemon(true);
                        return t;
                    });

    public AiChatServiceImpl(
            AiProviderService providers,
            AiKnowledgeService knowledge,
            AiToolRegistry tools,
            AiSecretCodec secrets,
            AiAccessContextResolver access,
            AiConversationStore conversations,
            AiPromptFactory prompts,
            AiKnowledgePublicationService publication,
            AiChatAttachmentService attachments,
            @Qualifier("aiChatExecutor") TaskExecutor executor) {
        this.providers = providers;
        this.knowledge = knowledge;
        this.tools = tools;
        this.secrets = secrets;
        this.access = access;
        this.conversations = conversations;
        this.prompts = prompts;
        this.publication = publication;
        this.attachments = attachments;
        this.executor = executor;
    }

    @PreDestroy
    public void shutdown() {
        watchdog.shutdownNow();
    }

    @Override
    public SseEmitter stream(AiChatDTO dto, Long userId, String loginToken) {
        if (dto.getRegenerateReplyId() != null && dto.getConversationId() == null)
            throw new BusinessException("会话已过期，请新建对话");
        // Identity is resolved while the HTTP request is authenticated, then passed explicitly to
        // workers.
        AiAccessContext actor = access.resolve(userId);
        AiConversationStore.Lease lease = conversations.open(dto.getConversationId(), actor);
        SseEmitter emitter = new SseEmitter(270000L);
        Run run = new Run(userId, loginToken);
        FutureTask<Void> task =
                new FutureTask<>(
                        () -> {
                            run(dto, actor, lease, emitter, run);
                            return null;
                        });
        Runnable cancel =
                () -> {
                    run.cancel();
                    if (!run.finished.get()) task.cancel(true);
                };
        emitter.onTimeout(cancel);
        emitter.onError(error -> cancel.run());
        emitter.onCompletion(cancel);
        ScheduledFuture<?> deadline =
                watchdog.schedule(
                        () -> {
                            error(emitter, "本次查询已超时，请缩小范围后重试");
                            cancel.run();
                        },
                        250,
                        TimeUnit.SECONDS);
        run.deadline = deadline;
        run.heartbeat =
                watchdog.scheduleAtFixedRate(
                        () -> {
                            if (run.cancelled.get()) return;
                            try {
                                emitter.send(SseEmitter.event().comment("keepalive"));
                            } catch (Exception disconnected) {
                                cancel.run();
                                conversations.release(lease);
                            }
                        },
                        10,
                        10,
                        TimeUnit.SECONDS);
        try {
            executor.execute(task);
        } catch (RuntimeException rejected) {
            run.cancel();
            task.cancel(false);
            deadline.cancel(false);
            conversations.release(lease);
            error(emitter, "AI服务繁忙，请稍后重试");
        }
        // Cancellation before a queued task starts must release its distributed lock, too.
        emitter.onCompletion(
                () -> {
                    deadline.cancel(false);
                    conversations.release(lease);
                });
        return emitter;
    }

    private void run(
            AiChatDTO dto,
            AiAccessContext actor,
            AiConversationStore.Lease lease,
            SseEmitter emitter,
            Run run) {
        String requestId = UUID.randomUUID().toString();
        try {
            check(run);
            tools.refresh(actor);
            run.studentNumbers.addAll(lease.state().studentNumbers());
            String question = dto.getQuestion().trim();
            String regenerateReplyId = dto.getRegenerateReplyId();
            boolean edit = Boolean.TRUE.equals(dto.getReplaceLatestQuestion());
            List<AiConversationStore.Turn> history =
                    AiConversationStore.historyBeforeReply(lease.state(), question, regenerateReplyId, edit);
            AiConversationStore.ReplyRequest previous = regenerateReplyId == null ? null : lease.state().latestReply();
            AiProvider provider = providers.requireUsable(previous == null ? dto.getProviderId() : previous.providerId());
            List<String> attachmentIds = previous == null ? dto.getAttachmentIds() : previous.attachmentIds();
            List<AiChatAttachmentService.Attachment> files = previous == null
                    ? conversations.bindAttachments(lease, provider, attachmentIds)
                    : conversations.bindReplyAttachments(lease, provider, attachmentIds);
            AiApiType type = AiApiType.of(provider.getApiType());
            String thinkingCode = previous == null ? dto.getThinkingLevel() : previous.thinking();
            AiThinkingLevel thinking =
                    thinkingCode == null || thinkingCode.isBlank()
                            ? AiThinkingLevel.NONE
                            : AiThinkingLevel.of(thinkingCode);
            boolean useKnowledge = previous == null
                    ? !Boolean.FALSE.equals(dto.getUseKnowledge()) : previous.useKnowledge();
            Boolean webSearch = previous == null ? dto.getWebSearch() : previous.webSearch();
            send(
                    emitter,
                    "session",
                    Map.of(
                            "conversationId",
                            lease.state().id(),
                            "mode",
                            actor.staff() ? "STAFF" : "PUBLIC"));
            boolean business = lease.state().business();
            List<AiChatSourceVO> sources = List.of();
            String knowledgeFailure = "";
            if (useKnowledge && needsKnowledge(question, actor, !files.isEmpty())) {
                try {
                    sources = publication.publicSources(knowledge.retrievePublished(question, 8)).stream()
                            .map(this::sourceCopy).toList();
                } catch (DataAccessException e) {
                    knowledgeFailure = "知识库服务暂不可用，本轮未使用知识库资料。不能将此情况表述为没有相关制度，也不能编造本校制度或引用。";
                    log.warn("知识库数据库查询失败，本轮不引用知识库资料，请检查数据库增量脚本: {}", e.getClass().getSimpleName());
                    send(emitter, "notice", Map.of("message", "知识库服务暂不可用，本次回答未使用知识库资料"));
                }
            }
            send(emitter, "sources", Map.of("items", sources));
            List<Map<String, Object>> messages = new ArrayList<>();
            messages.add(message("system", prompts.system(actor, sources) + knowledgeFailure));
            for (var turn : history)
                messages.add(message(turn.role(), turn.content()));
            // Client-supplied history is deliberately ignored: it is forgeable and may belong to
            // another
            // identity.
            messages.add(attachments.userMessage(type, question, files));
            if (type != AiApiType.CHAT_COMPLETIONS)
                send(
                        emitter,
                        "notice",
                        Map.of("message", "当前模型协议不支持工具调用，仅提供资料问答；实时业务查询和联网搜索请切换支持工具的模型"));
            int count = 0;
            for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
                check(run);
                tools.refresh(actor);
                List<Map<String, Object>> definitions =
                        type == AiApiType.CHAT_COMPLETIONS
                                ? tools.definitions(actor, business)
                                : List.of();
                if (Boolean.FALSE.equals(webSearch)) {
                    definitions = definitions.stream()
                            .filter(definition -> !(definition.get("function") instanceof Map<?, ?> function)
                                    || !AiCommonToolService.TOOL_WEB_SEARCH.equals(function.get("name")))
                            .toList();
                }
                Round result =
                        call(
                                provider,
                                type,
                                thinking,
                                messages,
                                definitions,
                                run,
                                emitter,
                                actor);
                if (result.calls().isEmpty()) {
                    String answer = result.content();
                    if (answer.isBlank()) throw new BusinessException("模型未返回有效回答，请重试");
                    tools.refresh(actor);
                    check(run);
                    var reply = new AiConversationStore.ReplyRequest(
                            requestId, provider.getId(),
                            files.stream().map(AiChatAttachmentService.Attachment::id).toList(),
                            thinking.getCode(), useKnowledge, webSearch);
                    if (edit) {
                        conversations.completeReply(
                                lease, question, answer, business, run.studentNumbers, reply, regenerateReplyId,
                                Boolean.TRUE.equals(dto.getSaveHistory()), true);
                    } else if (Boolean.TRUE.equals(dto.getSaveHistory())) {
                        conversations.completeReply(
                                lease, question, answer, business, run.studentNumbers, reply, regenerateReplyId, true);
                    } else {
                        conversations.completeReply(
                                lease, question, answer, business, run.studentNumbers, reply, regenerateReplyId);
                    }
                    // Content was already forwarded incrementally; never send it twice.
                    send(
                            emitter,
                            "done",
                            Map.of(
                                    "replyId",
                                    reply.id(),
                                    "providerName",
                                    provider.getProviderName(),
                                    "chatModel",
                                    provider.getChatModel(),
                                    "thinking",
                                    thinking.getCode(),
                                    "sources",
                                    sources.size()));
                    run.finished.set(true);
                    emitter.complete();
                    return;
                }
                if (round == MAX_TOOL_ROUNDS || (count += result.calls().size()) > MAX_TOOL_CALLS)
                    throw new BusinessException("工具调用达到上限，请缩小查询范围");
                // Disable public search for the entire round if ANY business call is requested,
                // regardless
                // of order.
                business =
                        business
                                || result.calls().stream()
                                        .anyMatch(c -> AiToolRegistry.isBusiness(c.name()));
                List<Map<String, Object>> calls = new ArrayList<>();
                Set<String> ids = new HashSet<>();
                for (var call : result.calls()) {
                    if (call.id() == null || call.id().isBlank() || !ids.add(call.id()))
                        throw new BusinessException("模型工具调用标识无效");
                    calls.add(
                            Map.of(
                                    "id",
                                    call.id(),
                                    "type",
                                    "function",
                                    "function",
                                    Map.of("name", call.name(), "arguments", call.arguments())));
                }
                Map<String, Object> assistant = new LinkedHashMap<>();
                assistant.put("role", "assistant");
                assistant.put("content", null);
                assistant.put("tool_calls", calls);
                messages.add(assistant);
                for (var call : result.calls()) {
                    check(run);
                    tools.refresh(actor);
                    String visibleToolId = round + ":" + call.id();
                    long started = System.nanoTime();
                    sendTool(emitter, visibleToolId, call.name(), "running", "", Map.of());
                    AiToolResult outcome = Boolean.FALSE.equals(webSearch)
                            && AiCommonToolService.TOOL_WEB_SEARCH.equals(call.name())
                            ? new AiToolResult("联网搜索", "智能搜索已关闭", "{\"status\":\"DENIED_OR_INVALID\"}")
                            : tools.execute(call.name(), call.arguments(), actor, business, requestId);
                    check(run);
                    tools.refresh(actor);
                    Map<?, ?> outcomeData = json.readValue(outcome.json(), Map.class);
                    boolean failed =
                            Set.of("DENIED_OR_INVALID", "QUERY_FAILED")
                                    .contains(String.valueOf(outcomeData.get("status")));
                    Map<String, Object> details = new LinkedHashMap<>();
                    details.put("durationMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                    if (AiCommonToolService.TOOL_TIME.equals(call.name())
                            || AiCommonToolService.TOOL_WEB_SEARCH.equals(call.name())) {
                        details.put("result", outcomeData);
                    }
                    if (!failed) details.put("arguments", outcome.displayArguments());
                    sendTool(
                            emitter,
                            visibleToolId,
                            call.name(),
                            failed ? "error" : "done",
                            outcome.summary(),
                            details);
                    if (AiToolRegistry.isBusiness(call.name())) {
                        Object data = json.readValue(outcome.json(), Object.class);
                        collectStudentNumbers(data, run.studentNumbers);
                        send(
                                emitter,
                                "business_result",
                                Map.of("id", visibleToolId, "label", outcome.label(), "result", data));
                    }
                    Map<String, Object> tool = message("tool", outcome.json());
                    tool.put("tool_call_id", call.id());
                    messages.add(tool);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            emitter.complete();
        } catch (BusinessException e) {
            error(emitter, e.getMessage());
        } catch (IOException e) {
            if (!run.cancelled.get()) error(emitter, "模型连接中断，请稍后重试");
        } catch (Exception e) {
            log.warn(
                    "AI_CHAT_FAILED request={} actor={} type={}",
                    requestId,
                    actor.userId(),
                    e.getClass().getSimpleName());
            error(emitter, "AI服务暂不可用，请稍后重试");
        } finally {
            run.cancel();
            boolean interrupted = Thread.interrupted();
            try {
                conversations.release(lease);
            } finally {
                if (interrupted) Thread.currentThread().interrupt();
            }
        }
    }

    private Round call(
            AiProvider provider,
            AiApiType type,
            AiThinkingLevel thinking,
            List<Map<String, Object>> messages,
            List<Map<String, Object>> definitions,
            Run run,
            SseEmitter emitter,
            AiAccessContext actor)
            throws IOException, InterruptedException {
        Map<String, Object> body =
                AiRequestFactory.chatBody(
                        type, provider.getChatModel(), messages, thinking, definitions);
        String key = secrets.decode(provider.getApiKey());
        if (key == null || key.isBlank()) throw new BusinessException("模型密钥未配置");
        String requestJson = json.writeValueAsString(body);
        if (requestJson.length() > 240000) throw new BusinessException("查询上下文过大，请新建对话或缩小查询范围");
        HttpRequest.Builder request =
                HttpRequest.newBuilder(
                                URI.create(AiRequestFactory.chatUrl(type, provider.getBaseUrl())))
                        .timeout(Duration.ofSeconds(120))
                        .header("Content-Type", "application/json")
                        .header("Accept", "text/event-stream")
                        .header("Authorization", "Bearer " + key)
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        requestJson, StandardCharsets.UTF_8));
        if (type == AiApiType.DASHSCOPE) request.header("X-DashScope-SSE", "enable");
        HttpResponse<InputStream> response =
                client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        run.upstream.set(response.body());
        try (InputStream input = response.body()) {
            check(run);
            if (response.statusCode() != 200)
                throw new BusinessException("模型服务返回HTTP " + response.statusCode() + "，请稍后重试");
            AiToolCallParser.Accumulator accumulator = new AiToolCallParser.Accumulator();
            StringBuilder content = new StringBuilder();
            boolean finished = false;
            int received = 0;
            long thinkingStarted = 0;
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = boundedLine(reader)) != null) {
                    checkCancelled(run);
                    if ((received += line.length()) > 2000000)
                        throw new BusinessException("模型响应超过限制");
                    String payload =
                            line.startsWith("data:") ? line.substring(5).trim() : line.trim();
                    if ("[DONE]".equals(payload)) {
                        finished = true;
                        break;
                    }
                    for (var delta : AiToolCallParser.parseAll(type, line))
                        accumulator.accept(delta);
                    var event = AiStreamParser.parse(type, line);
                    if (event.isPresent()) {
                        if (event.get().kind() == AiStreamParser.Kind.ERROR)
                            throw new BusinessException("模型服务返回流式错误，请重试");
                        if (event.get().reasoningObserved() && thinking != AiThinkingLevel.NONE) {
                            if (thinkingStarted == 0) {
                                check(run);
                                tools.refresh(actor);
                                thinkingStarted = System.nanoTime();
                                send(emitter, "reasoning_status", Map.of("status", "running"));
                            }
                            // 只转发协议明确标记为公开摘要的正文。
                            if (event.get().publicSummary() && run.summaryLength < 4000) {
                                String text = event.get().text();
                                text = text.substring(0, Math.min(text.length(), 4000 - run.summaryLength));
                                run.summaryLength += text.length();
                                emitDelta("reasoning", text, emitter, actor, run);
                            }
                        }
                        if (event.get().kind() == AiStreamParser.Kind.CONTENT) {
                            if (thinkingStarted != 0) {
                                finishThinking(emitter, thinkingStarted);
                                thinkingStarted = 0;
                            }
                            String delta = event.get().text();
                            content.append(delta);
                            if (content.length() > MAX_TEXT)
                                throw new BusinessException("模型回答超过长度限制，请缩小问题范围");
                            emitDelta("content", delta, emitter, actor, run);
                        }
                    }
                    if (content.length() > MAX_TEXT)
                        throw new BusinessException("模型回答超过长度限制，请缩小问题范围");
                    if (hasFinishReason(type, payload)) finished = true;
                }
            }
            if (!finished) throw new BusinessException("模型响应未完整结束，请重试");
            if (thinkingStarted != 0) finishThinking(emitter, thinkingStarted);
            return new Round(content.toString(), accumulator.calls());
        } finally {
            run.upstream.set(null);
        }
    }

    private void finishThinking(SseEmitter emitter, long started) throws IOException {
        send(emitter, "reasoning_status", Map.of(
                "status", "done", "durationMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)));
    }

    /** 在会话授权检查后逐段转发用户可见文本。 */
    private void emitDelta(String event, String text, SseEmitter emitter, AiAccessContext actor, Run run)
            throws IOException, InterruptedException {
        checkCancelled(run);
        long now = System.nanoTime();
        if (now >= run.nextOutputAuthorizationCheck) {
            check(run);
            tools.refresh(actor);
            run.nextOutputAuthorizationCheck = now + TimeUnit.SECONDS.toNanos(1);
        }
        if (!text.isEmpty()) sendText(emitter, event, text);
    }

    /** 附件理解和实时记录查询不先检索无关制度；明确询问制度时仍查询知识库。 */
    private boolean needsKnowledge(String question, AiAccessContext actor, boolean hasAttachments) {
        if (question.matches("[你好您好嗨哈喽谢谢再见早上下午晚上好！!。？?\\s]{1,16}")) return false;
        boolean policy = question.matches("(?s).*(知识库|制度|政策|规定|办法|规则|流程|条件|如何|怎么|材料|依据|条款).*");
        if (hasAttachments) return policy && question.matches("(?s).*(知识库|本校|学校|校内).*");
        if (!actor.staff()) return true;
        boolean records = question.matches(
                "(?s).*(查询|查一下|查下|查一查|查看|查|学号|寝室|宿舍|处分|违纪|综测|获奖|请假|applicationId).*");
        return policy || !records;
    }

    private boolean hasFinishReason(AiApiType type, String payload) {
        if (payload.isBlank() || !payload.startsWith("{")) return false;
        try {
            Map<?, ?> root = json.readValue(payload, Map.class);
            if ("response.completed".equals(root.get("type"))) return true;
            Object choices = root.get("choices");
            if (type == AiApiType.DASHSCOPE && root.get("output") instanceof Map<?, ?> output)
                choices = output.get("choices");
            if (choices instanceof List<?> list
                    && !list.isEmpty()
                    && list.get(0) instanceof Map<?, ?> choice) {
                Object reason = choice.get("finish_reason");
                if ("length".equals(reason) || "content_filter".equals(reason))
                    throw new BusinessException("模型回答被截断，请缩小问题范围");
                return reason != null && !"null".equals(reason);
            }
            return false;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            return false;
        }
    }

    private String boundedLine(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        int ch;
        while ((ch = reader.read()) != -1) {
            if (ch == '\n') break;
            if (ch != '\r') line.append((char) ch);
            if (line.length() > 131072) throw new BusinessException("模型分片超过限制");
        }
        return ch == -1 && line.isEmpty() ? null : line.toString();
    }

    private AiChatSourceVO sourceCopy(AiChatSourceVO source) {
        AiChatSourceVO safe = new AiChatSourceVO();
        safe.setDocId(source.getDocId());
        safe.setScore(source.getScore());
        safe.setDocName(source.getDocName());
        safe.setSnippet(source.getSnippet());
        safe.setContent(source.getContent());
        return safe;
    }

    private void collectStudentNumbers(Object value, Set<String> target) {
        if (value instanceof Map<?, ?> map) {
            if (map.get("studentNo") instanceof String no && no.matches("[A-Za-z0-9_-]{1,40}"))
                target.add(no);
            map.values().forEach(v -> collectStudentNumbers(v, target));
        } else if (value instanceof Collection<?> list)
            list.forEach(v -> collectStudentNumbers(v, target));
    }

    private static Map<String, Object> message(String role, String content) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("role", role);
        result.put("content", content);
        return result;
    }

    private void send(SseEmitter emitter, String event, Object value) throws IOException {
        emitter.send(
                SseEmitter.event()
                        .name(event)
                        .data(json.writeValueAsString(value), MediaType.TEXT_PLAIN));
    }

    private void sendText(SseEmitter emitter, String event, String text) throws IOException {
        send(emitter, event, Map.of("text", text));
    }

    private void sendTool(SseEmitter emitter, String id, String name, String status, String summary,
                          Map<String, Object> details)
            throws IOException {
        Map<String, Object> event = new LinkedHashMap<>(details);
        event.put("id", id);
        event.put("name", name);
        event.put("label", AiToolRegistry.labelOf(name));
        event.put("status", status);
        event.put("summary", summary);
        send(emitter, "tool", event);
    }

    private void error(SseEmitter emitter, String text) {
        try {
            send(emitter, "error", Map.of("message", text));
            emitter.complete();
        } catch (Exception ignored) {
            emitter.complete();
        }
    }

    private void checkCancelled(Run run) throws InterruptedException {
        if (run.cancelled.get() || Thread.currentThread().isInterrupted())
            throw new InterruptedException();
    }

    private void check(Run run) throws InterruptedException {
        checkCancelled(run);
        // isLogin(Object) accepts a login ID, NOT a token. Use the explicit-token API:
        // it also rejects expired, kicked-out, replaced and inactive/frozen tokens without
        // requiring the request ThreadLocal in this asynchronous worker.
        Object loggedIn = cn.dev33.satoken.stp.StpUtil.getLoginIdByToken(run.loginToken);
        if (loggedIn == null || !run.owner.toString().equals(loggedIn.toString()))
            throw new BusinessException("登录已失效，请重新登录");
    }

    private record Round(String content, List<AiToolCallParser.ToolCall> calls) {}

    private static final class Run {
        private final Long owner;
        private final String loginToken;

        Run(Long owner, String loginToken) {
            this.owner = owner;
            this.loginToken = loginToken;
        }

        private final AtomicBoolean cancelled = new AtomicBoolean();
        private final AtomicBoolean finished = new AtomicBoolean();
        private final AtomicReference<InputStream> upstream = new AtomicReference<>();
        private final Set<String> studentNumbers = new HashSet<>();
        private long nextOutputAuthorizationCheck;
        private int summaryLength;
        private volatile ScheduledFuture<?> deadline;
        private volatile ScheduledFuture<?> heartbeat;

        void cancel() {
            cancelled.set(true);
            if (deadline != null) deadline.cancel(false);
            if (heartbeat != null) heartbeat.cancel(false);
            InputStream body = upstream.getAndSet(null);
            if (body != null)
                try {
                    body.close();
                } catch (IOException ignored) {
                }
        }
    }
}
