package com.kk.stumanager.modules.ai.conversation;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.security.AiAccessContext;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiChatAttachmentService;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.*;

/**
 * Ephemeral, bounded server-owned conversation context. Nothing is written to Redis or disk. State
 * disappears on restart; multi-instance deployments need sticky routing for ongoing chats.
 * Synchronization covers short in-memory operations only, never model/SQL calls.
 */
@Component
public class AiConversationStore {
    private static final long TTL = Duration.ofMinutes(30).toMillis();
    private static final long LEASE_TTL = Duration.ofSeconds(330).toMillis();
    private static final long RATE_WINDOW = Duration.ofMinutes(1).toMillis();
    private static final int MAX_CONVERSATIONS = 128;
    private static final int MAX_PER_USER = 4;
    private static final int MAX_ACTIVE_USERS = 2048;
    private static final int MAX_HISTORY_CHARS = 36000;
    private final Clock clock;
    private final AiChatAttachmentService attachments;
    private final Map<String, Entry> conversations = new HashMap<>();
    private final Map<Long, Lock> locks = new HashMap<>();
    private final Map<Long, Rate> rates = new HashMap<>();

    @Autowired
    public AiConversationStore(AiChatAttachmentService attachments) {
        this(Clock.systemUTC(), attachments);
    }

    AiConversationStore(Clock clock, AiChatAttachmentService attachments) {
        this.clock = clock;
        this.attachments = attachments;
    }

    public record Turn(String role, String content) {}

    /** 重生成时复用原轮次的模型和附件选项。 */
    public record ReplyRequest(String id, Long providerId, List<String> attachmentIds,
                               String thinking, boolean useKnowledge) {
        public ReplyRequest {
            attachmentIds = attachmentIds == null ? List.of() : List.copyOf(attachmentIds);
        }
    }

    public record State(
            String id,
            Long owner,
            String authorization,
            List<Turn> history,
            boolean business,
            Set<String> studentNumbers,
            ReplyRequest latestReply) {
        public State {
            history = List.copyOf(history);
            studentNumbers =
                    studentNumbers == null
                            ? Set.of()
                            : Set.copyOf(studentNumbers.stream().limit(200).toList());
        }

        public State(
                String id, Long owner, String authorization, List<Turn> history, boolean business) {
            this(id, owner, authorization, history, business, Set.of(), null);
        }
    }

    // Lease shape retained so the orchestration layer does not depend on the storage mechanism.
    public record Lease(State state, String lockKey, String lockToken) {}

    private record Entry(State state, long expiresAt) {}

    private record Lock(String token, long expiresAt) {}

    private record Rate(int count, long expiresAt) {}

    public synchronized Lease open(String requested, AiAccessContext actor) {
        long now = clock.millis();
        cleanup(now);
        if (requested != null) validateId(requested);
        Rate rate = rates.get(actor.userId());
        if (rate != null && rate.count() >= 12) throw new BusinessException("请求过于频繁，请稍后重试");
        if (rate == null && rates.size() >= MAX_ACTIVE_USERS)
            throw new BusinessException("AI服务繁忙，请稍后重试");
        rates.put(
                actor.userId(),
                new Rate(
                        rate == null ? 1 : rate.count() + 1,
                        rate == null ? now + RATE_WINDOW : rate.expiresAt()));
        if (locks.containsKey(actor.userId())) throw new BusinessException("已有对话正在处理中，请稍后重试");
        State state;
        if (requested == null) {
            if (conversations.size() >= MAX_CONVERSATIONS
                    || conversations.values().stream()
                                    .filter(e -> e.state().owner().equals(actor.userId()))
                                    .count()
                            >= MAX_PER_USER) throw new BusinessException("临时会话数量已达上限，请清空旧对话或稍后重试");
            state =
                    new State(
                            UUID.randomUUID().toString(),
                            actor.userId(),
                            actor.authorizationVersion(),
                            List.of(),
                            false);
        } else {
            Entry entry = conversations.get(key(actor.userId(), requested));
            if (entry == null) throw new BusinessException("会话已过期或服务已重启，请新建对话");
            state = entry.state();
            if (!state.authorization().equals(actor.authorizationVersion())) {
                attachments.releaseConversation(state.owner(), state.id());
                state =
                        new State(
                                requested,
                                actor.userId(),
                                actor.authorizationVersion(),
                                List.of(),
                                false);
            }
        }
        String token = UUID.randomUUID().toString();
        conversations.put(key(actor.userId(), state.id()), new Entry(state, now + TTL));
        locks.put(actor.userId(), new Lock(token, now + LEASE_TTL));
        return new Lease(state, actor.userId().toString(), token);
    }

    public void complete(Lease lease, String question, String answer, boolean business) {
        complete(lease, question, answer, business, Set.of());
    }

    public void complete(
            Lease lease,
            String question,
            String answer,
            boolean business,
            Set<String> studentNumbers) {
        completeReply(lease, question, answer, business, studentNumbers, null, null);
    }

    public synchronized void completeReply(
            Lease lease, String question, String answer, boolean business, Set<String> studentNumbers,
            ReplyRequest reply, String regenerateReplyId) {
        long now = clock.millis();
        cleanup(now);
        String key = key(lease.state().owner(), lease.state().id());
        requireCurrent(lease);
        // Keep complete turns in context; reject an oversized turn instead of silently truncating.
        if (question == null
                || answer == null
                || question.length() + answer.length() > MAX_HISTORY_CHARS)
            throw new BusinessException("本轮对话过长，请缩小查询范围");
        List<Turn> turns = new ArrayList<>(historyBeforeReply(lease.state(), question, regenerateReplyId));
        turns.add(new Turn("user", question));
        turns.add(new Turn("assistant", answer));
        while (turns.size() > 12
                || turns.stream().mapToInt(t -> t.content().length()).sum() > MAX_HISTORY_CHARS)
            turns.subList(0, 2).clear();
        State state =
                new State(
                        lease.state().id(),
                        lease.state().owner(),
                        lease.state().authorization(),
                        turns,
                        business,
                        studentNumbers,
                        reply);
        conversations.put(key, new Entry(state, now + TTL));
    }

    /** 重生成只读取末轮之前的上下文；旧回答在新回答成功时才被替换。 */
    public static List<Turn> historyBeforeReply(State state, String question, String regenerateReplyId) {
        List<Turn> history = state.history();
        if (regenerateReplyId == null) return history;
        if (state.latestReply() == null || !regenerateReplyId.equals(state.latestReply().id())
                || !history.get(history.size() - 2).content().equals(question)) {
            throw new BusinessException("只能重新生成当前会话的最新回复");
        }
        return history.subList(0, history.size() - 2);
    }

    /** 在会话锁内绑定附件，避免清空会话与问答启动并发时重新挂上已取消的附件。 */
    public synchronized List<AiChatAttachmentService.Attachment> bindAttachments(
            Lease lease, AiProvider provider, List<String> ids) {
        cleanup(clock.millis());
        requireCurrent(lease);
        return attachments.bind(lease.state().owner(), lease.state().id(), provider, ids);
    }

    public synchronized List<AiChatAttachmentService.Attachment> bindReplyAttachments(
            Lease lease, AiProvider provider, List<String> ids) {
        cleanup(clock.millis());
        requireCurrent(lease);
        return attachments.bind(lease.state().owner(), lease.state().id(), provider, ids, false);
    }

    private void requireCurrent(Lease lease) {
        Entry current = conversations.get(key(lease.state().owner(), lease.state().id()));
        Lock lock = locks.get(lease.state().owner());
        if (lock == null || !lock.token().equals(lease.lockToken()) || current == null
                || !current.state().authorization().equals(lease.state().authorization()))
            throw new BusinessException("会话已取消或过期，请新建对话");
    }

    public synchronized void delete(Long userId, String id) {
        validateId(id);
        if (conversations.remove(key(userId, id)) != null) attachments.releaseConversation(userId, id);
    }

    public synchronized void release(Lease lease) {
        if (lease == null) return;
        Lock lock = locks.get(lease.state().owner());
        if (lock != null && lock.token().equals(lease.lockToken()))
            locks.remove(lease.state().owner());
    }

    @Scheduled(fixedDelay = 60000)
    public synchronized void cleanupExpired() {
        cleanup(clock.millis());
    }

    private void cleanup(long now) {
        conversations.values().removeIf(e -> {
            if (e.expiresAt() > now) return false;
            attachments.releaseConversation(e.state().owner(), e.state().id());
            return true;
        });
        locks.values().removeIf(e -> e.expiresAt() <= now);
        rates.values().removeIf(e -> e.expiresAt() <= now);
    }

    private static void validateId(String id) {
        if (id == null
                || !id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw new BusinessException("会话标识无效");
    }

    private static String key(Long owner, String id) {
        return owner + ":" + id;
    }
}
