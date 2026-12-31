package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginGuardProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Redis 版登录失败锁定：计数与锁跨实例共享。
 *
 * INCR + EXPIRE 用 Lua 保证首次计数即带窗口 TTL；命中阈值后写入独立 lock 键，
 * 锁定期内直接 429，不再执行 BCrypt 比对。锁释放后计数已清零，重新获得完整尝试次数。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisLoginAttemptGuard implements LoginAttemptGuard {

    private static final String ACCOUNT_FAIL = "auth:login:fail:account:";
    private static final String ACCOUNT_LOCK = "auth:login:lock:account:";
    private static final String IP_FAIL = "auth:login:fail:ip:";
    private static final String IP_LOCK = "auth:login:lock:ip:";

    private static final RedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>(
            "local c = redis.call('INCR', KEYS[1]) "
                    + "if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end "
                    + "return c",
            Long.class);

    private final StringRedisTemplate redis;
    private final LoginGuardProperties properties;

    public RedisLoginAttemptGuard(StringRedisTemplate redis, LoginGuardProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    @Override
    public void assertAllowed(String account, String ip) {
        String accountKey = LoginAttemptGuard.normalize(account);
        String ipKey = LoginAttemptGuard.normalize(ip);
        try {
            long remaining = Math.max(
                    remainingLockSeconds(accountKey.isEmpty() ? null : ACCOUNT_LOCK + accountKey),
                    remainingLockSeconds(ipKey.isEmpty() ? null : IP_LOCK + ipKey));
            if (remaining > 0) {
                throw locked(remaining);
            }
        } catch (DataAccessException e) {
            throw redisUnavailable("读取登录锁定状态", e);
        }
    }

    @Override
    public void recordFailure(String account, String ip) {
        String accountKey = LoginAttemptGuard.normalize(account);
        String ipKey = LoginAttemptGuard.normalize(ip);
        try {
            if (!accountKey.isEmpty()) {
                recordOne(ACCOUNT_FAIL + accountKey, ACCOUNT_LOCK + accountKey, properties.getMaxFailures());
            }
            if (!ipKey.isEmpty()) {
                recordOne(IP_FAIL + ipKey, IP_LOCK + ipKey, properties.getIpMaxFailures());
            }
        } catch (DataAccessException e) {
            throw redisUnavailable("记录登录失败次数", e);
        }
    }

    @Override
    public void recordSuccess(String account, String ip) {
        String accountKey = LoginAttemptGuard.normalize(account);
        String ipKey = LoginAttemptGuard.normalize(ip);
        try {
            if (!accountKey.isEmpty()) {
                redis.delete(List.of(ACCOUNT_FAIL + accountKey, ACCOUNT_LOCK + accountKey));
            }
            if (!ipKey.isEmpty()) {
                redis.delete(List.of(IP_FAIL + ipKey, IP_LOCK + ipKey));
            }
        } catch (DataAccessException e) {
            throw redisUnavailable("清除登录失败次数", e);
        }
    }

    private void recordOne(String failKey, String lockKey, int threshold) {
        Long count = redis.execute(INCR_WITH_TTL, List.of(failKey),
                String.valueOf(properties.getFailureWindowSeconds()));
        if (count != null && count >= threshold) {
            redis.opsForValue().set(lockKey, "1", Duration.ofSeconds(properties.getLockSeconds()));
            redis.delete(failKey);
        }
    }

    private long remainingLockSeconds(String lockKey) {
        if (lockKey == null) {
            return 0;
        }
        Long ttl = redis.getExpire(lockKey, TimeUnit.SECONDS);
        if (ttl == null || ttl == -2) {
            return 0;
        }
        return ttl > 0 ? ttl : properties.getLockSeconds();
    }

    private BusinessException locked(long remainingSeconds) {
        long minutes = Math.max(1, (remainingSeconds + 59) / 60);
        return new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                "登录失败次数过多，请 " + minutes + " 分钟后再试");
    }

    private BusinessException redisUnavailable(String action, DataAccessException cause) {
        log.error("Redis {}失败", action, cause);
        return new BusinessException(ErrorCode.ERROR, "登录服务暂不可用，请稍后重试");
    }
}
