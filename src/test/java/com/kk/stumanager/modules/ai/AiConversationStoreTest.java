package com.kk.stumanager.modules.ai.conversation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.kk.stumanager.modules.ai.service.AiChatAttachmentService;
import com.kk.stumanager.modules.ai.entity.AiProvider;

import com.kk.stumanager.modules.ai.security.AiAccessContext;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;

class AiConversationStoreTest {
    private static final class TestClock extends Clock {
        long now;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(now);
        }

        void advance(Duration duration) {
            now += duration.toMillis();
        }
    }

    final TestClock clock = new TestClock();
    final AiChatAttachmentService attachments = mock(AiChatAttachmentService.class);
    final AiConversationStore store = new AiConversationStore(clock, attachments);

    AiAccessContext actor(long id) {
        return new AiAccessContext(
                id, Set.of("counselor"), Set.of("leave:approve"), null, List.of(7L), false);
    }

    @Test
    void historyLivesOnlyInThisInstanceAndIsOwnerBound() {
        var lease = store.open(null, actor(1));
        store.complete(lease, "问题", "回答", true, Set.of("20260001"));
        store.release(lease);
        assertThatThrownBy(() -> store.open(lease.state().id(), actor(2)))
                .hasMessageContaining("会话已过期");
        var continued = store.open(lease.state().id(), actor(1));
        assertThat(continued.state().history())
                .containsExactly(
                        new AiConversationStore.Turn("user", "问题"),
                        new AiConversationStore.Turn("assistant", "回答"));
        assertThat(continued.state().business()).isTrue();
        assertThat(continued.state().studentNumbers()).containsExactly("20260001");
        assertThatThrownBy(() -> new AiConversationStore(attachments).open(lease.state().id(), actor(1)))
                .hasMessageContaining("服务已重启");
    }

    @Test
    void replacesOnlyTheLatestReplyAfterSuccessfulRegeneration() {
        var actor = actor(1);
        var first = store.open(null, actor);
        var original = new AiConversationStore.ReplyRequest("old", 7L, List.of("file"), "high", true);
        store.completeReply(first, "同一个问题", "旧回答", false, Set.of(), original, null);
        store.release(first);

        var interrupted = store.open(first.state().id(), actor);
        assertThat(AiConversationStore.historyBeforeReply(interrupted.state(), "同一个问题", "old")).isEmpty();
        assertThatThrownBy(() -> AiConversationStore.historyBeforeReply(interrupted.state(), "其他问题", "old"))
                .hasMessageContaining("最新回复");
        store.release(interrupted);

        var retry = store.open(first.state().id(), actor);
        assertThat(retry.state().history()).hasSize(2);
        assertThat(retry.state().latestReply()).isEqualTo(original);
        var replacement = new AiConversationStore.ReplyRequest("new", 7L, List.of("file"), "high", true);
        store.completeReply(retry, "同一个问题", "新回答", false, Set.of(), replacement, "old");
        store.release(retry);

        var next = store.open(first.state().id(), actor);
        assertThat(next.state().history()).containsExactly(
                new AiConversationStore.Turn("user", "同一个问题"),
                new AiConversationStore.Turn("assistant", "新回答"));
        assertThatThrownBy(() -> AiConversationStore.historyBeforeReply(next.state(), "同一个问题", "old"))
                .hasMessageContaining("最新回复");
        store.release(next);
    }

    @Test
    void authorizationChangeClearsBusinessHistory() {
        var lease = store.open(null, actor(1));
        store.complete(lease, "问题", "处分记录", true, Set.of("20260001"));
        store.release(lease);
        var changed = new AiAccessContext(1L, Set.of("student"), Set.of(), null, List.of(), true);
        var reopened = store.open(lease.state().id(), changed);
        assertThat(reopened.state().history()).isEmpty();
        assertThat(reopened.state().business()).isFalse();
        assertThat(reopened.state().studentNumbers()).isEmpty();
        verify(attachments).releaseConversation(1L, lease.state().id());
    }

    @Test
    void deleteDoesNotResurrectAndCannotDeleteAnotherUsersSession() {
        var lease = store.open(null, actor(1));
        store.delete(2L, lease.state().id());
        verifyNoInteractions(attachments);
        store.complete(lease, "问题", "回答", false);
        store.delete(1L, lease.state().id());
        verify(attachments).releaseConversation(1L, lease.state().id());
        assertThatThrownBy(() -> store.complete(lease, "问题", "回答", false))
                .hasMessageContaining("取消或过期");
    }

    @Test
    void attachmentBindingUsesLiveLeaseAndCannotResurrectDeletedConversation() {
        var lease = store.open(null, actor(1));
        var provider = new AiProvider();
        store.bindAttachments(lease, provider, List.of("file-id"));
        verify(attachments).bind(1L, lease.state().id(), provider, List.of("file-id"));
        store.delete(1L, lease.state().id());
        clearInvocations(attachments);
        assertThatThrownBy(() -> store.bindAttachments(lease, provider, List.of("file-id")))
                .hasMessageContaining("取消或过期");
        verifyNoInteractions(attachments);
    }

    @Test
    void expirationAndCleanupDoNotRequireRedisOrBackgroundNetworkAccess() {
        var lease = store.open(null, actor(1));
        store.release(lease);
        clock.advance(Duration.ofMinutes(30));
        store.cleanupExpired();
        verify(attachments).releaseConversation(1L, lease.state().id());
        assertThatThrownBy(() -> store.open(lease.state().id(), actor(1)))
                .hasMessageContaining("会话已过期");
    }

    @Test
    void leaseExpiryPreventsOldCompletionOrUnlockingNewRequest() {
        var first = store.open(null, actor(1));
        clock.advance(Duration.ofSeconds(331));
        var second = store.open(first.state().id(), actor(1));
        store.release(first);
        assertThatThrownBy(() -> store.complete(first, "旧问题", "旧回答", false))
                .hasMessageContaining("取消或过期");
        assertThatThrownBy(() -> store.open(second.state().id(), actor(1)))
                .hasMessageContaining("已有对话");
        store.complete(second, "新问题", "新回答", false);
    }

    @Test
    void historyHasTurnAndCharacterLimits() {
        String id = null;
        for (int i = 0; i < 10; i++) {
            var lease = store.open(id, actor(1));
            id = lease.state().id();
            store.complete(lease, "问".repeat(3000), "答".repeat(3000), false);
            store.release(lease);
        }
        var lease = store.open(id, actor(1));
        assertThat(lease.state().history()).hasSize(12);
        assertThat(lease.state().history().stream().mapToInt(t -> t.content().length()).sum())
                .isLessThanOrEqualTo(36000);
        assertThatThrownBy(() -> store.complete(lease, "问", "答".repeat(36000), false))
                .hasMessageContaining("过长");
    }

    @Test
    void rateLimitAndPerUserCapacityAreBounded() {
        String id = null;
        for (int i = 0; i < 12; i++) {
            var lease = store.open(id, actor(1));
            id = lease.state().id();
            store.release(lease);
        }
        String previous = id;
        assertThatThrownBy(() -> store.open(previous, actor(1))).hasMessageContaining("频繁");
        clock.advance(Duration.ofMinutes(1));
        for (int i = 0; i < 3; i++) {
            var lease = store.open(null, actor(1));
            store.release(lease);
        }
        assertThatThrownBy(() -> store.open(null, actor(1))).hasMessageContaining("会话数量");
    }

    @Test
    void globalCapacityExpiresInsteadOfGrowingWithoutBound() {
        for (long i = 1; i <= 128; i++) {
            var lease = store.open(null, actor(i));
            store.release(lease);
        }
        assertThatThrownBy(() -> store.open(null, actor(129))).hasMessageContaining("会话数量");
        clock.advance(Duration.ofMinutes(30));
        assertThat(store.open(null, actor(129)).state().history()).isEmpty();
    }

    @Test
    void concurrentOpenAllowsOnlyOneActiveRequest() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Boolean> attempt =
                    () -> {
                        start.await();
                        try {
                            store.open(null, actor(1));
                            return true;
                        } catch (com.kk.stumanager.common.exception.BusinessException denied) {
                            return false;
                        }
                    };
            Future<Boolean> first = pool.submit(attempt), second = pool.submit(attempt);
            start.countDown();
            assertThat(List.of(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
    }
}
