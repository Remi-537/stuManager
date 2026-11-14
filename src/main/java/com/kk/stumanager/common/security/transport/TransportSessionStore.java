package com.kk.stumanager.common.security.transport;

/**
 * 报文加密会话存储。
 *
 * app.redis.enabled=true 时用 Redis（多实例共享），关闭时退回进程内 Map（单机调试）。
 * 会话里只保存派生后的 AES-256 密钥；ECDH 私钥与共享密钥都不落库。
 */
public interface TransportSessionStore {

    /**
     * 保存会话密钥。
     *
     * @param sessionId  会话 ID
     * @param key        AES-256 密钥（32 字节）
     * @param ttlSeconds 有效期
     */
    void save(String sessionId, byte[] key, int ttlSeconds);

    /**
     * 读取会话密钥并滑动续期。
     *
     * @param sessionId  会话 ID
     * @param ttlSeconds 续期时长
     * @return 密钥；不存在或已过期返回 null
     */
    byte[] find(String sessionId, int ttlSeconds);

    /**
     * 登记一次性 nonce，用于防重放。
     *
     * @return true=首次出现；false=重复
     */
    boolean registerNonce(String sessionId, String nonce, int ttlSeconds);
}
