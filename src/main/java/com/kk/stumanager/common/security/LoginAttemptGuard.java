package com.kk.stumanager.common.security;

import java.util.Locale;

/**
 * 登录失败次数限制与临时锁定。
 *
 * 调用顺序必须是：assertAllowed → 校验账号密码 → 成功 recordSuccess / 失败 recordFailure。
 * 账号与 IP 双维度计数，避免只按账号计数时攻击者换账号撞库，或只按 IP 计数时 NAT 下误伤。
 */
public interface LoginAttemptGuard {

    /** 登录前检查账号 / IP 是否处于锁定期；命中时抛 429。 */
    void assertAllowed(String account, String ip);

    /** 记录一次"账号或密码错误"；达到阈值后锁定。 */
    void recordFailure(String account, String ip);

    /** 登录成功后清除该账号与来源 IP 的失败计数。 */
    void recordSuccess(String account, String ip);

    /** 账号大小写不敏感（与数据库排序规则一致），空白统一归一。 */
    static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
