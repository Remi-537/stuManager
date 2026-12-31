package com.kk.stumanager.modules.ai.conversation;

import com.kk.stumanager.modules.ai.security.AiAccessContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AiChatArchiveTest {
    @Autowired
    private AiChatArchive archive;

    @Test
    void recoversTrustedHistoryAndScopesDisplayToTheSameAuthorization() {
        var actor = new AiAccessContext(100L, Set.of("counselor"), Set.of(), 1L, List.of(11L), false);
        var other = new AiAccessContext(101L, actor.roles(), actor.permissions(), 1L, List.of(11L), false);
        var changed = new AiAccessContext(100L, actor.roles(), actor.permissions(), 1L, List.of(12L), false);
        String id = UUID.randomUUID().toString();
        var reply = new AiConversationStore.ReplyRequest("latest", 7L, List.of(), "none", true);
        var state = new AiConversationStore.State(id, actor.userId(), actor.authorizationVersion(), List.of(
                new AiConversationStore.Turn("user", "咨询流程"),
                new AiConversationStore.Turn("assistant", "请联系学院")),
                false, Set.of(), reply, true);

        archive.save(state, "咨询流程", 100);
        archive.saveDisplay(actor, id, Map.of("replyId", "latest", "messages", List.of("仅用于展示")));
        archive.saveDisplay(actor, id, Map.of("replyId", "stale", "messages", List.of("过期的回调")));

        assertThat(archive.load(actor, id)).isEqualTo(state);
        assertThat(archive.detail(actor, id).display()).isEqualTo(List.of("仅用于展示"));
        assertThat(archive.list(other)).extracting(AiChatArchive.Summary::id).doesNotContain(id);
        assertThat(archive.load(changed, id)).isNull();
        assertThatThrownBy(() -> archive.detail(other, id)).hasMessageContaining("会话不存在");
        assertThat(archive.delete(other.userId(), id)).isFalse();
        var revised = new AiConversationStore.State(id, changed.userId(), changed.authorizationVersion(),
                state.history(), false, Set.of(), reply, true);
        archive.save(revised, "授权调整后的对话", 200);
        assertThat(archive.load(actor, id)).isNull();
        assertThat(archive.load(changed, id)).isEqualTo(revised);
        assertThat(archive.detail(changed, id).summary().title()).isEqualTo("授权调整后的对话");
        assertThat(archive.delete(actor.userId(), id)).isTrue();
        assertThat(archive.load(changed, id)).isNull();
    }
}
