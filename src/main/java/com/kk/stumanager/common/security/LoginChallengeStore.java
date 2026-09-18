package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录一次性凭证（nonce）存储：给"取公钥"与"提交登录"两个请求之间建立**一次性的配对关系**。
 *
 * 【它解决什么】RSA-OAEP 只保证"密码不被中间人看见"，不保证"这条登录请求不能被原样重发"。
 * 攻击者抓到一个完整登录包（含密文）后重放，仍能以该用户身份登录。
 * 加一条服务端签发、只能用一次、60 秒过期的 nonce 后：抓到的包第二次提交必失败。
 *
 * 【当前实现的边界（诚实记录）】进程内 Map ⇒ 单实例有效。多实例部署需要：
 *   ① 粘性会话把取公钥与登录打到同一节点（不推荐，扩缩容即失效）；或
 *   ② 换 Redis：SETEX nonce TTL NX + DEL 的原子消费（与项目引入 Redis 后一起做）。
 * 这一点在 docs/23 的整改记录里已列为待办，不假装已支持集群。
 *
 * 【为什么不用时间戳由前端自报】前端时钟不可信：允许客户端自报时间等于让攻击者自己决定有效期。
 * 过期判定一律以服务端签发时刻 + 服务端 TTL 为准，前端连时间都不用传。
 */
@Slf4j
@Component
public class LoginChallengeStore {

    /** nonce → 过期时刻（epochMilli）。单条 ~64 字节，登录峰值量级下内存可忽略 */
    private final Map<String, Long> pending = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final LoginCryptoProperties properties;

    public LoginChallengeStore(LoginCryptoProperties properties) {
        this.properties = properties;
    }

    /**
     * 签发一次性 nonce。
     *
     * @return 22 字符 URL-safe Base64（128 位随机数，够防碰撞与穷举）
     */
    public String issue() {
        purgeExpired();
        byte[] buffer = new byte[16];
        random.nextBytes(buffer);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
        pending.put(nonce, System.currentTimeMillis() + properties.getChallengeTtlSeconds() * 1000L);
        return nonce;
    }

    /**
     * 消费 nonce：不存在、已用过、已过期都抛"登录凭证已失效"（对外同一句文案，不告诉攻击者差在哪）。
     *
     * <p>用 remove 的返回值判定"是否首次消费"：并发提交同一个包时只有一个请求能拿到值，
     * 另一个必然拿到 null ⇒ 天然单次使用，无需额外加锁。</p>
     */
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