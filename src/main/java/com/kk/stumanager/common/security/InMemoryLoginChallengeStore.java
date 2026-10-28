package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单机内存版 nonce 存储。
 *
 * 仅用于 app.redis.enabled=false 的测试 / 本地调试；多实例部署必须使用
 * {@link RedisLoginChallengeStore}，否则取公钥与登录落到不同节点时 nonce 无法配对。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false")
public class InMemoryLoginChallengeStore implements LoginChallengeStore {

    /** nonce → 过期时刻（epochMilli）。单条 ~64 字节，登录峰值量级下内存可忽略 */
    private final Map<String, Long> pending = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final LoginCryptoProperties properties;

    public InMemoryLoginChallengeStore(LoginCryptoProperties properties) {
        this.properties = properties;
    }

    @Override
    public String issue() {
        purgeExpired();
        byte[] buffer = new byte[16];
        random.nextBytes(buffer);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
        pending.put(nonce, System.currentTimeMillis() + properties.getChallengeTtlSeconds() * 1000L);
        return nonce;
    }

    /**
     * 用 remove 的返回值判定"是否首次消费"：并发提交同一个包时只有一个请求能拿到值，
     * 另一个必然拿到 null ⇒ 天然单次使用，无需额外加锁。
     */
    @Override
    public void consume(String nonce) {
        if (nonce == null || nonce.isBlank()) {
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
        Long expireAt = pending.remove(nonce.trim());
        if (expireAt == null) {
            log.warn("登录 nonce 校验失败（不存在或已被使用）");
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
        if (expireAt < System.currentTimeMillis()) {
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
    }

    /** 顺带清理过期项：登录是低频动作，不必为此单开定时线程 */
    private void purgeExpired() {
        long now = System.currentTimeMillis();
        if (pending.size() > 512) {
            pending.entrySet().removeIf(entry -> entry.getValue() < now);
        }
    }
}
