package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * Redis 版加密会话存储：多实例共享，客户端握手与后续请求可落到不同节点。
 *
 * 密钥以 Base64 存入 value，Redis TTL 负责过期；读取后续期实现滑动窗口。
 * nonce 用 SET NX 原子登记，并发重放同一个 nonce 时只有一个请求能成功。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisTransportSessionStore implements TransportSessionStore {

    private static final String SESSION_PREFIX = "crypto:sess:";
    private static final String NONCE_PREFIX = "crypto:nonce:";

    private final StringRedisTemplate redis;

    public RedisTransportSessionStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void save(String sessionId, byte[] key, int ttlSeconds) {
        try {
            redis.opsForValue().set(SESSION_PREFIX + sessionId,
                    Base64.getEncoder().encodeToString(key), ttlSeconds, TimeUnit.SECONDS);
        } catch (DataAccessException e) {
            log.error("Redis 写入加密会话失败", e);
            throw new BusinessException(ErrorCode.ERROR, ErrorCode.TRANSPORT_CRYPTO_INVALID.getMsg());
        }
    }

    @Override
    public byte[] find(String sessionId, int ttlSeconds) {
        String stored;
        try {
            stored = redis.opsForValue().get(SESSION_PREFIX + sessionId);
            if (stored == null) {
                return null;
            }
            redis.expire(SESSION_PREFIX + sessionId, ttlSeconds, TimeUnit.SECONDS);
        } catch (DataAccessException e) {
            log.error("Redis 读取加密会话失败", e);
            throw new BusinessException(ErrorCode.ERROR, ErrorCode.TRANSPORT_CRYPTO_INVALID.getMsg());
        }
        return Base64.getDecoder().decode(stored);
    }

    @Override
    public boolean registerNonce(String sessionId, String nonce, int ttlSeconds) {
        try {
            Boolean fresh = redis.opsForValue().setIfAbsent(
                    NONCE_PREFIX + sessionId + ":" + nonce, "1", ttlSeconds, TimeUnit.SECONDS);
            return Boolean.TRUE.equals(fresh);
        } catch (DataAccessException e) {
            log.error("Redis 登记加密 nonce 失败", e);
            throw new BusinessException(ErrorCode.ERROR, ErrorCode.TRANSPORT_CRYPTO_INVALID.getMsg());
        }
    }
}
