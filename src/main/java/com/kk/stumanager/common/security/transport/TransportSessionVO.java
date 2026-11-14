package com.kk.stumanager.common.security.transport;

import lombok.Data;

/** 会话创建响应：后续请求用 sessionId 定位 AES 密钥。 */
@Data
public class TransportSessionVO {

    private String sessionId;

    private int ttlSeconds;

    private long serverTime;
}
