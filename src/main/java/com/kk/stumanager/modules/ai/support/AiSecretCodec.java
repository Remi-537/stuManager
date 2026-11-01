package com.kk.stumanager.modules.ai.support;

import org.jasypt.encryption.StringEncryptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * API Key 的落库编解码。
 *
 * 【策略】项目已引入 Jasypt，但它的加密器在没有配置口令时会在首次使用时抛错。
 * 因此这里做"能力探测"：
 *  - 配了 jasypt.encryptor.password → 走加密，落库值带 `enc:` 前缀；
 *  - 没配 → 明文落库（本地/毕设演示场景），但接口**仍然不回传明文**。
 * 这样既不破坏现有启动配置，也不会把加密变成硬依赖。
 */
@Component
public class AiSecretCodec {

    private static final String PREFIX = "enc:";

    private final ObjectProvider<StringEncryptor> encryptorProvider;

    private final String encryptorPassword;

    public AiSecretCodec(ObjectProvider<StringEncryptor> encryptorProvider,
                         @Value("${jasypt.encryptor.password:}") String encryptorPassword) {
        this.encryptorProvider = encryptorProvider;
        this.encryptorPassword = encryptorPassword;
    }

    /** 加密：空值原样返回；无加密能力时原样返回 */
    public String encode(String plain) {
        if (plain == null || plain.isBlank() || !available()) {
            return plain;
        }
        try {
            return PREFIX + encryptor().encrypt(plain.trim());
        } catch (Exception ignored) {
            return plain;
        }
    }

    /** 解密：非 `enc:` 前缀视为明文（兼容历史数据与未加密环境） */
    public String decode(String stored) {
        if (stored == null || stored.isBlank()) {
            return stored;
        }
        if (!stored.startsWith(PREFIX) || !available()) {
            return stored;
        }
        try {
            return encryptor().decrypt(stored.substring(PREFIX.length()));
        } catch (Exception ignored) {
            return "";
        }
    }

    /** 掩码：只露首 3 位与末 4 位，前端用来判断"配过没有" */
    public String mask(String stored) {
        String plain = decode(stored);
        if (plain == null || plain.isBlank()) {
            return "";
        }
        if (plain.length() <= 8) {
            return "****";
        }
        return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 4);
    }

    private boolean available() {
        return encryptorPassword != null && !encryptorPassword.isBlank()
                && encryptorProvider.getIfAvailable() != null;
    }

    private StringEncryptor encryptor() {
        return encryptorProvider.getObject();
    }
}
