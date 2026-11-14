package com.kk.stumanager.common.security.transport;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 报文传输加密配置（application.yml 的 security.transport.crypto 配置节）。
 *
 * enabled=false 时整个加密层不注册，前端握手返回 disabled，所有请求保持原有明文 JSON（仅本地调试）；
 * enforce=true 时未携带加密会话的 JSON 请求会被拒绝，生产环境应保持开启。
 */
@Data
@Component
@ConfigurationProperties(prefix = "security.transport.crypto")
public class TransportCryptoProperties {

    /** 总开关：关闭后不注册过滤器，握手接口返回 disabled */
    private boolean enabled = false;

    /** 是否强制所有 JSON 请求必须加密；关闭可用于旧客户端过渡，但会允许明文降级 */
    private boolean enforce = false;

    /** EC P-256 私钥（Base64 编码的 PKCS#8），与 publicKey 同时配置，用于服务端密钥固定 */
    private String privateKey = "";

    /** EC P-256 公钥（Base64 编码的 X.509/SPKI），与 privateKey 同时配置 */
    private String publicKey = "";

    /** 密钥标识：随握手下发，客户端回传；轮换密钥时递增 */
    private String keyId = "transport-1";

    /** 加密会话有效期（秒），滑动续期 */
    private int sessionTtlSeconds = 7200;

    /** 请求时间戳允许的时钟偏差（秒） */
    private int clockSkewSeconds = 300;

    /** 请求 nonce 去重保留时长（秒），应不小于时钟偏差窗口 */
    private int nonceTtlSeconds = 300;
}
