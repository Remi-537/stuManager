package com.kk.stumanager.common.security.transport;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单机内存版加密会话存储。
 *
 * 仅用于 app.redis.enabled=false 的测试 / 本地调试；多实例部署必须使用
 * {@link RedisTransportSessionStore}，否则握手与后续请求落到不同节点时会话找不到。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false")
public class InMemoryTransportSessionStore implements TransportSessionStore {

    private final Map<String, SessionEntry> sessions = new ConcurrentHashMap<>();
    private final Map<String, Long> nonces = new ConcurrentHashMap<>();

    @Override
    public void save(String sessionId, byte[] key, int ttlSeconds) {
        purgeExpired();
        sessions.put(sessionId, new SessionEntry(key.clone(),
                System.currentTimeMillis() + ttlSeconds * 1000L));
    }

    @Override
    public byte[] find(String sessionId, int ttlSeconds) {
        long now = System.currentTimeMillis();
        byte[][] found = new byte[1][];
        sessions.compute(sessionId, (id, entry) -> {
            if (entry == null || entry.expireAt() < now) {
                return null;
            }
            found[0] = entry.key();
            return new SessionEntry(entry.key(), now + ttlSeconds * 1000L);
        });
        return found[0];
    }

    @Override
    public boolean registerNonce(String sessionId, String nonce, int ttlSeconds) {
        purgeExpired();
        long now = System.currentTimeMillis();
        long expireAt = now + ttlSeconds * 1000L;
        boolean[] fresh = new boolean[1];
        nonces.compute(sessionId + ":" + nonce, (key, existing) -> {
            if (existing == null || existing < now) {
                fresh[0] = true;
                return expireAt;
            }
            return existing;
        });
        return fresh[0];
    }

    private void purgeExpired() {
        long now = System.currentTimeMillis();
        if (sessions.size() > 2048) {
            sessions.entrySet().removeIf(entry -> entry.getValue().expireAt() < now);
        }
        if (nonces.size() > 8192) {
            nonces.entrySet().removeIf(entry -> entry.getValue() < now);
        }
    }

    private record SessionEntry(byte[] key, long expireAt) {
    }
}
