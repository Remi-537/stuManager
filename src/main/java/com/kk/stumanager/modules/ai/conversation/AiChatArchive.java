package com.kk.stumanager.modules.ai.conversation;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.security.AiAccessContext;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** 分离服务端可信上下文和供界面恢复的消息快照。 */
@Repository
public class AiChatArchive {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public AiChatArchive(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public record Summary(String id, String title, long createdAt, long updatedAt) {}

    public record Detail(Summary summary, List<AiConversationStore.Turn> turns, Object display,
                         AiConversationStore.ReplyRequest latestReply) {}

    public List<Summary> list(AiAccessContext actor) {
        return jdbc.query("""
                SELECT id, title, created_at, updated_at
                FROM ai_chat_archive
                WHERE owner_id = ? AND authorization_scope = ?
                ORDER BY updated_at DESC
                """, (row, index) -> new Summary(row.getString(1), row.getString(2),
                row.getLong(3), row.getLong(4)), actor.userId(), scope(actor.authorizationVersion()));
    }

    public Detail detail(AiAccessContext actor, String id) {
        return jdbc.query("""
                SELECT id, title, created_at, updated_at, state_json, display_json
                FROM ai_chat_archive
                WHERE id = ? AND owner_id = ? AND authorization_scope = ?
                """, (row, index) -> {
            var state = json.readValue(row.getString(5), AiConversationStore.State.class);
            String display = row.getString(6);
            return new Detail(new Summary(row.getString(1), row.getString(2), row.getLong(3), row.getLong(4)),
                    state.history(), display == null ? null : json.readValue(display, Object.class), state.latestReply());
        }, id, actor.userId(), scope(actor.authorizationVersion())).stream().findFirst()
                .orElseThrow(() -> new BusinessException("会话不存在或已失效"));
    }

    AiConversationStore.State load(AiAccessContext actor, String id) {
        return jdbc.query("""
                SELECT state_json FROM ai_chat_archive
                WHERE id = ? AND owner_id = ? AND authorization_scope = ?
                """, (row, index) -> json.readValue(row.getString(1), AiConversationStore.State.class),
                id, actor.userId(), scope(actor.authorizationVersion())).stream().findFirst().orElse(null);
    }

    void save(AiConversationStore.State state, String question, long now) {
        String title = question.replaceAll("\\s+", " ").strip();
        int length = title.codePointCount(0, title.length());
        if (length > 48) title = title.substring(0, title.offsetByCodePoints(0, 48));
        jdbc.update("""
                INSERT INTO ai_chat_archive
                  (id, owner_id, authorization_scope, title, created_at, updated_at, state_json)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  title = IF(authorization_scope = VALUES(authorization_scope), title, VALUES(title)),
                  authorization_scope = VALUES(authorization_scope),
                  updated_at = VALUES(updated_at), state_json = VALUES(state_json), display_json = NULL
                """, state.id(), state.owner(), scope(state.authorization()), title, now, now,
                json.writeValueAsString(state));
    }

    public void saveDisplay(AiAccessContext actor, String id, Map<String, Object> display) {
        Object messages = display.get("messages");
        String value = json.writeValueAsString(messages);
        if (!(messages instanceof List<?>) || value.getBytes(StandardCharsets.UTF_8).length > 512_000)
            throw new BusinessException("会话展示记录过大或格式无效");
        jdbc.update("""
                UPDATE ai_chat_archive SET display_json = ?
                WHERE id = ? AND owner_id = ? AND authorization_scope = ?
                  AND JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.latestReply.id')) = ?
                """, value, id, actor.userId(), scope(actor.authorizationVersion()), display.get("replyId"));
    }

    public void rename(AiAccessContext actor, String id, String title) {
        if (title == null || title.isBlank() || title.length() > 96)
            throw new BusinessException("对话标题须为 1 至 96 个字符");
        jdbc.update("""
                UPDATE ai_chat_archive SET title = ?
                WHERE id = ? AND owner_id = ? AND authorization_scope = ?
                """, title.strip(), id, actor.userId(), scope(actor.authorizationVersion()));
    }

    boolean delete(Long owner, String id) {
        return jdbc.update("DELETE FROM ai_chat_archive WHERE id = ? AND owner_id = ?", id, owner) > 0;
    }

    private byte[] scope(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
