package com.kk.stumanager.common.security.transport;

import lombok.Data;

/** 握手响应：下发服务端临时/静态 EC 公钥与算法标识。 */
@Data
public class TransportHandshakeVO {

    private boolean enabled;

    private String algorithm;

    private String keyId;

    /** Base64 的 X.509/SPKI 公钥 */
    private String publicKey;

    private int sessionTtlSeconds;

    private long serverTime;

    /** 未开启加密时不下发公钥，前端据此走明文分支（仅本地调试）。 */
    public static TransportHandshakeVO disabled() {
        TransportHandshakeVO vo = new TransportHandshakeVO();
        vo.setEnabled(false);
        return vo;
    }
}
