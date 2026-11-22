package com.kk.stumanager.modules.ai.support;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * AI 供应商 API Key 的落库编解码。
 *
 * 【策略】项目已移除 Jasypt，不再对落库值做加密：encode / decode 均为明文透传，
 * 但接口仍只回传掩码，前端拿不到明文。
 *
 * 历史版本可能写入过带 `enc:` 前缀的 Jasypt 密文，这些值已无法解密：
 * decode 遇到时返回空串并告警，避免把密文当作 Key 发出去，需在后台重新填写。
 */
@Slf4j
@Component
public class AiSecretCodec {

    private static final String LEGACY_PREFIX = "enc:";

    /** 明文透传，保持入参原样 */
    public String encode(String plain) {
        return plain;
    }

    /** 明文透传；历史 Jasypt 密文返回空串 */
    public String decode(String stored) {
        if (stored == null || stored.isBlank()) {
            return stored;
        }
        if (stored.startsWith(LEGACY_PREFIX)) {
            log.warn("检测到 Jasypt 遗留密文，已无法解密，请到后台重新填写该 AI 供应商的 API Key");
            return "";
        }
        return stored;
    }

    /** 掩码：只露首 3 位与末 4 位，前端用来判断"配过没有" */
    public String mask(String stored) {
        if (stored == null || stored.isBlank() || stored.startsWith(LEGACY_PREFIX)) {
            return "";
        }
        String plain = decode(stored);
        if (plain.length() <= 8) {
            return "****";
        }
        return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 4);
    }
}
