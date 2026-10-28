package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import com.kk.stumanager.modules.system.config.LoginGuardProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginAttemptGuardTest {

    private LoginGuardProperties properties(int maxFailures, int ipMaxFailures) {
        LoginGuardProperties properties = new LoginGuardProperties();
        properties.setMaxFailures(maxFailures);
        properties.setIpMaxFailures(ipMaxFailures);
        properties.setFailureWindowSeconds(900);
        properties.setLockSeconds(900);
        return properties;
    }

    @Test
    @DisplayName("未达阈值可继续尝试，达到阈值后账号锁定")
    void accountLocksAtThreshold() {
        InMemoryLoginAttemptGuard guard = new InMemoryLoginAttemptGuard(properties(3, 30));

        guard.recordFailure("Alice", "10.0.0.1");
        guard.recordFailure("alice", "10.0.0.1");
        assertThatCode(() -> guard.assertAllowed("ALICE", "10.0.0.1")).doesNotThrowAnyException();

        guard.recordFailure("alice", "10.0.0.1");
        BusinessException error = assertThrows(BusinessException.class,
                () -> guard.assertAllowed("alice", "10.0.0.1"));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
        assertThat(error.getMessage()).contains("分钟后再试");
    }

    @Test
    @DisplayName("登录成功后清除账号与 IP 的失败计数")
    void successResetsCounters() {
        InMemoryLoginAttemptGuard guard = new InMemoryLoginAttemptGuard(properties(2, 30));

        guard.recordFailure("alice", "10.0.0.1");
        guard.recordFailure("alice", "10.0.0.1");
        assertThrows(BusinessException.class, () -> guard.assertAllowed("alice", "10.0.0.1"));

        guard.recordSuccess("alice", "10.0.0.1");
        assertThatCode(() -> guard.assertAllowed("alice", "10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("同一 IP 连续试不同账号，达到 IP 阈值后整体锁定")
    void ipLocksAcrossAccounts() {
        InMemoryLoginAttemptGuard guard = new InMemoryLoginAttemptGuard(properties(100, 2));

        guard.recordFailure("alice", "10.0.0.9");
        guard.recordFailure("bob", "10.0.0.9");

        BusinessException error = assertThrows(BusinessException.class,
                () -> guard.assertAllowed("carol", "10.0.0.9"));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.TOO_MANY_REQUESTS);
        assertThatCode(() -> guard.assertAllowed("alice", "10.0.0.10")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("锁定期结束后自动恢复，并重新获得完整尝试次数")
    void lockExpires() {
        LoginGuardProperties properties = properties(2, 30);
        AtomicLong now = new AtomicLong(1_000_000L);
        InMemoryLoginAttemptGuard guard = new InMemoryLoginAttemptGuard(properties, now::get);

        guard.recordFailure("alice", "10.0.0.1");
        guard.recordFailure("alice", "10.0.0.1");
        assertThrows(BusinessException.class, () -> guard.assertAllowed("alice", "10.0.0.1"));

        now.addAndGet(properties.getLockSeconds() * 1000L + 1);
        assertThatCode(() -> guard.assertAllowed("alice", "10.0.0.1")).doesNotThrowAnyException();

        guard.recordFailure("alice", "10.0.0.1");
        assertThatCode(() -> guard.assertAllowed("alice", "10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("内存版 nonce 只能消费一次")
    void nonceIsSingleUse() {
        LoginCryptoProperties crypto = new LoginCryptoProperties();
        crypto.setChallengeTtlSeconds(60);
        InMemoryLoginChallengeStore store = new InMemoryLoginChallengeStore(crypto);

        String nonce = store.issue();
        store.consume(nonce);

        BusinessException error = assertThrows(BusinessException.class, () -> store.consume(nonce));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.LOGIN_CREDENTIAL_INVALID);
    }
}
