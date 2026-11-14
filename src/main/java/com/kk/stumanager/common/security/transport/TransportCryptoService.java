package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 报文加密协议实现（ECDH P-256 → HKDF-SHA256 → AES-256-GCM）。
 *
 * 【握手】
 *   GET  /crypto/handshake → 服务端 EC 公钥 + keyId
 *   POST /crypto/session   → 客户端临时公钥；服务端做 ECDH，派生会话密钥并返回 sessionId
 *   之后所有 JSON 请求携带 X-Crypto-Session / X-Crypto-Ts / X-Crypto-Nonce，
 *   请求体为 {"iv": base64, "data": base64(密文||16 字节 tag)}。
 *
 * 【AAD 为什么带方法、路径、查询串、时间戳、nonce】
 *   GCM 只保证密文完整性，不保证"这团密文没被搬到别的接口/别的时间重放"。
 *   把这些字段放进 AAD，任何一项被改都会解密失败，同时 nonce 一次性登记拦住重放。
 *   路径取 context-path 之后的部分，客户端只需用自己请求的相对路径参与计算，
 *   不受 dev(/api-dev) 与 prod(/api) 前缀差异影响。
 *
 * 【校验顺序：先解密后登记 nonce】
 *   与登录 nonce 同理：先做一次高成本的 GCM 校验当"准入门票"，
 *   否则任何人都能拿随机 nonce 批量占用存储（DoS 面）。
 */
@Slf4j
@Service
public class TransportCryptoService {

    public static final String HEADER_SESSION = "X-Crypto-Session";
    public static final String HEADER_TIMESTAMP = "X-Crypto-Ts";
    public static final String HEADER_NONCE = "X-Crypto-Nonce";
    public static final String HEADER_ENCRYPTED = "X-Crypto-Encrypted";

    /** HKDF 的 info，换协议版本时改这里，新旧客户端自然分叉 */
    static final String HKDF_INFO = "stuManager-transport-v1";

    private static final String SESSION_KEY_ALGORITHM = "AES";
    private static final String GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int AES_KEY_BYTES = 32;
    private static final int SESSION_ID_BYTES = 24;
    private static final java.util.regex.Pattern NONCE_PATTERN =
            java.util.regex.Pattern.compile("[A-Za-z0-9_-]{16,128}");

    private final SecureRandom secureRandom = new SecureRandom();
    private final TransportCryptoProperties properties;
    private final TransportKeyHolder keyHolder;
    private final TransportSessionStore sessionStore;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TransportCryptoService(TransportCryptoProperties properties,
                                  TransportKeyHolder keyHolder,
                                  TransportSessionStore sessionStore) {
        this.properties = properties;
        this.keyHolder = keyHolder;
        this.sessionStore = sessionStore;
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public boolean isEnforce() {
        return properties.isEnabled() && properties.isEnforce();
    }

    /** 握手：未开启时返回 enabled=false，前端据此保持明文（仅本地调试）。 */
    public TransportHandshakeVO handshake() {
        if (!properties.isEnabled()) {
            return TransportHandshakeVO.disabled();
        }
        TransportHandshakeVO vo = new TransportHandshakeVO();
        vo.setEnabled(true);
        vo.setAlgorithm(TransportKeyHolder.ALGORITHM);
        vo.setKeyId(keyHolder.getKeyId());
        vo.setPublicKey(keyHolder.getPublicKeyBase64());
        vo.setSessionTtlSeconds(properties.getSessionTtlSeconds());
        vo.setServerTime(System.currentTimeMillis());
        return vo;
    }

    /**
     * 建会话：ECDH + HKDF 派生 AES 密钥，sessionId 只做定位，密钥本身不下发也不落日志。
     */
    public TransportSessionVO createSession(TransportSessionCreateDTO dto) {
        if (!properties.isEnabled()) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "服务端未开启加密传输");
        }
        if (dto.getKeyId() == null || !dto.getKeyId().equals(keyHolder.getKeyId())) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_KEY_MISMATCH);
        }
        byte[] sharedSecret = keyHolder.deriveSharedSecret(dto.getClientPublicKey());
        byte[] salt = sha256(concat(
                Base64.getDecoder().decode(dto.getClientPublicKey().trim()),
                keyHolder.getPublicKeySpki()));
        byte[] sessionKey = hkdfSha256(sharedSecret, salt, HKDF_INFO.getBytes(StandardCharsets.UTF_8),
                AES_KEY_BYTES);
        byte[] sessionIdBytes = new byte[SESSION_ID_BYTES];
        secureRandom.nextBytes(sessionIdBytes);
        String sessionId = Base64.getUrlEncoder().withoutPadding().encodeToString(sessionIdBytes);
        sessionStore.save(sessionId, sessionKey, properties.getSessionTtlSeconds());

        TransportSessionVO vo = new TransportSessionVO();
        vo.setSessionId(sessionId);
        vo.setTtlSeconds(properties.getSessionTtlSeconds());
        vo.setServerTime(System.currentTimeMillis());
        return vo;
    }

    /** 请求是否自称加密（带了会话头）。 */
    public boolean hasCryptoHeaders(HttpServletRequest request) {
        String sessionId = request.getHeader(HEADER_SESSION);
        return sessionId != null && !sessionId.isBlank();
    }

    /**
     * 校验并解密请求。
     *
     * @param request 当前请求（用于方法/路径/查询串/头）
     * @param body    原始请求体；GET/DELETE 等无体请求传空数组
     * @return 解密结果（sessionId、会话密钥、请求 AAD、明文请求体）
     * @throws BusinessException 1003/1004/1005
     */
    public DecryptedRequest decrypt(HttpServletRequest request, byte[] body) {
        String sessionId = requireHeader(request, HEADER_SESSION);
        String timestampRaw = requireHeader(request, HEADER_TIMESTAMP);
        String nonce = requireHeader(request, HEADER_NONCE);
        if (!NONCE_PATTERN.matcher(nonce).matches()) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "加密随机数格式错误");
        }

        long timestamp;
        try {
            timestamp = Long.parseLong(timestampRaw);
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "加密时间戳格式错误");
        }
        long skewMillis = Math.abs(System.currentTimeMillis() - timestamp);
        if (skewMillis > properties.getClockSkewSeconds() * 1000L) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "请求时间与服务器偏差过大");
        }

        byte[] sessionKey = sessionStore.find(sessionId, properties.getSessionTtlSeconds());
        if (sessionKey == null) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_SESSION_EXPIRED);
        }

        String aad = buildAad(request, timestampRaw, nonce);
        byte[] plainBody = body.length == 0 ? new byte[0] : decryptBody(sessionKey, aad, body);

        if (!sessionStore.registerNonce(sessionId, nonce, properties.getNonceTtlSeconds())) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "重复的加密请求");
        }
        return new DecryptedRequest(sessionId, sessionKey, aad, plainBody);
    }

    /** 加密响应体：请求 AAD 追加 "\nresponse"，防止把响应密文当请求重放。 */
    public byte[] encryptResponse(byte[] sessionKey, String requestAad, byte[] plaintext) {
        String aad = responseAad(requestAad);
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(GCM_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(sessionKey, SESSION_KEY_ALGORITHM),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(plaintext);

            CryptoEnvelope envelope = new CryptoEnvelope();
            envelope.setIv(Base64.getEncoder().encodeToString(iv));
            envelope.setData(Base64.getEncoder().encodeToString(encrypted));
            return objectMapper.writeValueAsBytes(envelope);
        } catch (GeneralSecurityException e) {
            log.error("响应报文加密失败", e);
            throw new BusinessException(ErrorCode.ERROR, "响应加密失败");
        }
    }

    private byte[] decryptBody(byte[] sessionKey, String requestAad, byte[] body) {
        try {
            CryptoEnvelope envelope = objectMapper.readValue(body, CryptoEnvelope.class);
            byte[] iv = Base64.getDecoder().decode(envelope.getIv());
            byte[] encrypted = Base64.getDecoder().decode(envelope.getData());
            if (iv.length != GCM_IV_BYTES || encrypted.length < GCM_TAG_BITS / 8) {
                throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "加密报文长度异常");
            }
            Cipher cipher = Cipher.getInstance(GCM_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(sessionKey, SESSION_KEY_ALGORITHM),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(requestAad.getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(encrypted);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 解析失败、tag 校验失败、AAD 不匹配都归为同一类：不泄露具体原因
            log.warn("请求报文解密失败: {}", e.getMessage());
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID);
        }
    }

    /**
     * 请求 AAD：METHOD \n context-path 之后的路径[?query] \n ts \n nonce。
     * 客户端用自己请求的相对路径与查询串计算，与部署前缀无关。
     */
    static String buildAad(HttpServletRequest request, String timestamp, String nonce) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = contextPath.isEmpty() || !uri.startsWith(contextPath)
                ? uri : uri.substring(contextPath.length());
        if (path.isEmpty()) {
            path = "/";
        }
        String query = request.getQueryString();
        String target = query == null || query.isEmpty() ? path : path + "?" + query;
        return request.getMethod() + "\n" + target + "\n" + timestamp + "\n" + nonce;
    }

    static String responseAad(String requestAad) {
        return requestAad + "\nresponse";
    }

    private static String requireHeader(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_REQUIRED,
                    "缺少加密请求头 " + name);
        }
        return value;
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = new byte[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }

    static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /**
     * RFC 5869 HKDF-SHA256。本项目一次只派生 32 字节（单个 T 块），
     * 但仍按标准实现 extract + expand，便于用标准测试向量校验。
     */
    static byte[] hkdfSha256(byte[] ikm, byte[] salt, byte[] info, int length) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] effectiveSalt = salt == null || salt.length == 0 ? new byte[32] : salt;
            mac.init(new SecretKeySpec(effectiveSalt, "HmacSHA256"));
            byte[] prk = mac.doFinal(ikm);

            byte[] previous = new byte[0];
            byte[] result = new byte[length];
            int offset = 0;
            int blockIndex = 1;
            while (offset < length) {
                mac.init(new SecretKeySpec(prk, "HmacSHA256"));
                mac.update(previous);
                mac.update(info);
                mac.update((byte) blockIndex);
                previous = mac.doFinal();
                int chunk = Math.min(previous.length, length - offset);
                System.arraycopy(previous, 0, result, offset, chunk);
                offset += chunk;
                blockIndex++;
            }
            return result;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HKDF-SHA256 不可用", e);
        }
    }

    /** 解密结果；key 与 aad 供过滤器加密本次响应使用。 */
    public record DecryptedRequest(String sessionId, byte[] key, String aad, byte[] body) {
    }

    /** 加密报文信封，字段名与前端约定一致。 */
    @Data
    public static class CryptoEnvelope {
        private String iv;
        private String data;
    }
}
