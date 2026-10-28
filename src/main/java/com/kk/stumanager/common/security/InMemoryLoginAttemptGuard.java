package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginGuardProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * 单机内存版登录失败锁定：只用于 app.redis.enabled=false 的测试 / 本地调试。
 * 多实例部署必须使用 {@link RedisLoginAttemptGuard}，否则各节点计数互不相通。
 */
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false")
public class InMemoryLoginAttemptGuard implements LoginAttemptGuard {

    private final LoginGuardProperties properties;
    private final LongSupplier clock;
    private final Map<String, Window> accountFailures = new ConcurrentHashMap<>();
    private final Map<String, Long> accountLocks = new ConcurrentHashMap<>();
    private final Map<String, Window> ipFailures = new ConcurrentHashMap<>();
    private final Map<String, Long> ipLocks = new ConcurrentHashMap<>();

    @Autowired
    public InMemoryLoginAttemptGuard(LoginGuardProperties properties) {
        this(properties, System::currentTimeMillis);
    }

    InMemoryLoginAttemptGuard(LoginGuardProperties properties, LongSupplier clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void assertAllowed(String account, String ip) {
        purgeExpired();
        ensureNotLocked(accountLocks, LoginAttemptGuard.normalize(account));
        ensureNotLocked(ipLocks, LoginAttemptGuard.normalize(ip));
    }

    @Override
    public void recordFailure(String account, String ip) {
        String accountKey = LoginAttemptGuard.normalize(account);
        if (!accountKey.isEmpty()) {
            bump(accountFailures, accountLocks, accountKey, properties.getMaxFailures());
        }
        String ipKey = LoginAttemptGuard.normalize(ip);
        if (!ipKey.isEmpty()) {
            bump(ipFailures, ipLocks, ipKey, properties.getIpMaxFailures());
        }
    }

    @Override
    public void recordSuccess(String account, String ip) {
        String accountKey = LoginAttemptGuard.normalize(account);
        accountFailures.remove(accountKey);
        accountLocks.remove(accountKey);
        String ipKey = LoginAttemptGuard.normalize(ip);
        ipFailures.remove(ipKey);
        ipLocks.remove(ipKey);
    }

    private void bump(Map<String, Window> failures, Map<String, Long> locks, String key, int threshold) {
        long now = clock.getAsLong();
        long windowMs = properties.getFailureWindowSeconds() * 1000L;
        Window window = failures.compute(key, (k, previous) -> {
            if (previous == null || previous.expiresAt() <= now) {
                return new Window(1, now + windowMs);
            }
            return new Window(previous.count() + 1, previous.expiresAt());
        });
        if (window.count() >= threshold) {
            locks.put(key, now + properties.getLockSeconds() * 1000L);
            failures.remove(key);
        }
    }

    private void ensureNotLocked(Map<String, Long> locks, String key) {
        if (key.isEmpty()) {
            return;
        }
        Long lockUntil = locks.get(key);
        if (lockUntil == null) {
            return;
        }
        long now = clock.getAsLong();
        if (lockUntil > now) {
            throw locked(lockUntil - now);
        }
        locks.remove(key, lockUntil);
    }

    private BusinessException locked(long remainingMs) {
        long minutes = Math.max(1, (remainingMs + 59_999) / 60_000);
        return new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                "登录失败次数过多，请 " + minutes + " 分钟后再试");
    }

    /** 登录是低频动作，仅在映射较大时顺带清理，不单开定时线程。 */
    private void purgeExpired() {
        if (accountFailures.size() + ipFailures.size() < 1024) {
            return;
        }
        long now = clock.getAsLong();
        accountFailures.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        ipFailures.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        accountLocks.entrySet().removeIf(entry -> entry.getValue() <= now);
        ipLocks.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    private record Window(int count, long expiresAt) {
    }
}
