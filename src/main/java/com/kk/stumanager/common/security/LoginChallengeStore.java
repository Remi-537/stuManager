package com.kk.stumanager.common.security;

/**
 * 登录一次性凭证（nonce）存储：给"取公钥"与"提交登录"两个请求之间建立**一次性的配对关系**。
 *
 * 【它解决什么】RSA-OAEP 只保证"密码不被中间人看见"，不保证"这条登录请求不能被原样重发"。
 * 攻击者抓到一个完整登录包（含密文）后重放，仍能以该用户身份登录。
 * 加一条服务端签发、只能用一次、60 秒过期的 nonce 后：抓到的包第二次提交必失败。
 *
 * 【实现选择】app.redis.enabled=true 时由 Redis 实现（多实例共享、SET TTL 原子过期）；
 * 关闭时退回进程内 Map（仅单实例有效，供单元测试与无 Redis 的本地调试使用）。
 *
 * 【为什么不用时间戳由前端自报】前端时钟不可信：允许客户端自报时间等于让攻击者自己决定有效期。
 * 过期判定一律以服务端签发时刻 + 服务端 TTL 为准，前端连时间都不用传。
 */
public interface LoginChallengeStore {

    /**
     * 签发一次性 nonce。
     *
     * @return 22 字符 URL-safe Base64（128 位随机数，够防碰撞与穷举）
     */
    String issue();

    /**
     * 消费 nonce：不存在、已用过、已过期都抛"登录凭证已失效"（对外同一句文案，不告诉攻击者差在哪）。
     *
     * @param nonce 前端回传的一次性凭证
     */
    void consume(String nonce);
}
