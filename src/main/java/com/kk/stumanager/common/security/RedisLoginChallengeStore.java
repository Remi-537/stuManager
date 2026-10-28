package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * Redis 版 nonce 存储：多实例共享，取公钥与登录可以落到不同节点。
 *
 * 过期由 Redis TTL 负责；消费用 GETDEL（getAndDelete）保证"读取 + 删除"原子完成，
 * 并发重放同一个 nonce 时只有一个请求能拿到值。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisLoginChallengeStore implements LoginChallengeStore {

    private static final String KEY_PREFIX = "auth:login:nonce:";

    private final StringRedisTemplate redis;
    private final LoginCryptoProperties properties;
    private final SecureRandom random = new SecureRandom();

    public RedisLoginChallengeStore(StringRedisTemplate redis, LoginCryptoProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    @Override
    public String issue() {
        try {
            byte[] buffer = new byte[16];
            for (int attempt = 0; attempt < 3; attempt++) {
                random.nextBytes(buffer);
                String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
                Boolean stored = redis.opsForValue().setIfAbsent(
                        KEY_PREFIX + nonce, "1", properties.getChallengeTtlSeconds(), TimeUnit.SECONDS);
                if (Boolean.TRUE.equals(stored)) {
                    return nonce;
                }
            }
            log.error("登录 nonce 连续 3 次生成碰撞，请检查 Redis 随机源");
            throw new BusinessException(ErrorCode.ERROR, "登录服务暂不可用，请稍后重试");
        } catch (DataAccessException e) {
            log.error("Redis 写入登录 nonce 失败", e);
            throw new BusinessException(ErrorCode.ERROR, "登录服务暂不可用，请稍后重试");
        }
    }

    @Override
    public void consume(String nonce) {
        if (nonce == null || nonce.isBlank()) {
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
        String consumed;
        try {
            consumed = redis.opsForValue().getAndDelete(KEY_PREFIX + nonce.trim());
        } catch (DataAccessException e) {
            log.error("Redis 消费登录 nonce 失败", e);
            throw new BusinessException(ErrorCode.ERROR, "登录服务暂不可用，请稍后重试");
        }
        if (consumed == null) {
            log.warn("登录 nonce 校验失败（不存在、已被使用或已过期）");
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
    }
}
