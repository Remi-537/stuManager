package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransportCryptoServiceTest {

    private static final Base64.Encoder B64 = Base64.getEncoder();
    private static final Base64.Decoder B64D = Base64.getDecoder();

    private TransportCryptoService newService() {
        TransportCryptoProperties properties = new TransportCryptoProperties();
        properties.setEnabled(true);
        properties.setEnforce(true);
        properties.setKeyId("test-key");
        properties.setSessionTtlSeconds(120);
        properties.setClockSkewSeconds(300);
        properties.setNonceTtlSeconds(300);
        TransportKeyHolder keyHolder = new TransportKeyHolder(properties);
        return new TransportCryptoService(properties, keyHolder, new InMemoryTransportSessionStore());
    }

    @Test
    @DisplayName("HKDF-SHA256 与 RFC 5869 测试向量一致")
    void hkdfMatchesRfc5869Vector() {
        byte[] ikm = HexFormat.of().parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
        byte[] salt = HexFormat.of().parseHex("000102030405060708090a0b0c");
        byte[] info = HexFormat.of().parseHex("f0f1f2f3f4f5f6f7f8f9");
        byte[] okm = TransportCryptoService.hkdfSha256(ikm, salt, info, 42);
        assertThat(HexFormat.of().formatHex(okm)).isEqualTo(
                "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf"
                        + "34007208d5b887185865");
    }

    @Test
    @DisplayName("正常报文可解密，重放同一 nonce 被拒绝")
    void decryptsPayloadAndRejectsReplay() throws Exception {
        TransportCryptoService service = newService();
        ClientChannel channel = ClientChannel.open(service);
        byte[] plain = "{\"classId\":1,\"keyword\":\"张\"}".getBytes(StandardCharsets.UTF_8);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = "nonce-0123456789abcdef";

        MockHttpServletRequest request = request(timestamp, nonce, channel.sessionId);
        TransportCryptoService.DecryptedRequest result = service.decrypt(request,
                channel.encrypt(plain, "POST\n/students?classId=1\n" + timestamp + "\n" + nonce));

        assertThat(new String(result.body(), StandardCharsets.UTF_8)).isEqualTo(
                "{\"classId\":1,\"keyword\":\"张\"}");

        byte[] cipher = channel.encrypt(plain, "POST\n/students?classId=1\n" + timestamp + "\n" + nonce);
        BusinessException replay = assertThrows(BusinessException.class,
                () -> service.decrypt(request(timestamp, nonce, channel.sessionId), cipher));
        assertThat(replay.getErrorCode()).isEqualTo(ErrorCode.TRANSPORT_CRYPTO_INVALID);
    }

    @Test
    @DisplayName("查询串被篡改时解密失败")
    void rejectsTamperedAad() throws Exception {
        TransportCryptoService service = newService();
        ClientChannel channel = ClientChannel.open(service);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = "nonce-tamper-0123456789";

        byte[] cipher = channel.encrypt("{}".getBytes(StandardCharsets.UTF_8),
                "POST\n/students?classId=1\n" + timestamp + "\n" + nonce);
        MockHttpServletRequest tampered = request(timestamp, nonce, channel.sessionId);
        tampered.setQueryString("classId=2");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.decrypt(tampered, cipher));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.TRANSPORT_CRYPTO_INVALID);
    }

    @Test
    @DisplayName("未知会话返回 1004，时间戳偏差过大返回 1005")
    void rejectsUnknownSessionAndStaleTimestamp() throws Exception {
        TransportCryptoService service = newService();
        ClientChannel channel = ClientChannel.open(service);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = "nonce-session-0123456789";

        BusinessException unknown = assertThrows(BusinessException.class,
                () -> service.decrypt(request(timestamp, nonce, "not-exists"), new byte[0]));
        assertThat(unknown.getErrorCode()).isEqualTo(ErrorCode.TRANSPORT_CRYPTO_SESSION_EXPIRED);

        String stale = String.valueOf(System.currentTimeMillis() - 10 * 60 * 1000L);
        BusinessException expired = assertThrows(BusinessException.class,
                () -> service.decrypt(request(stale, nonce, channel.sessionId), new byte[0]));
        assertThat(expired.getErrorCode()).isEqualTo(ErrorCode.TRANSPORT_CRYPTO_INVALID);
    }

    @Test
    @DisplayName("服务端加密的响应可被客户端按响应 AAD 解开")
    void responseEncryptionRoundTrip() throws Exception {
        TransportCryptoService service = newService();
        ClientChannel channel = ClientChannel.open(service);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = "nonce-response-0123456789";
        String requestAad = "GET\n/auth/me\n" + timestamp + "\n" + nonce;

        byte[] encrypted = service.encryptResponse(channel.sessionKey, requestAad,
                "{\"code\":200}".getBytes(StandardCharsets.UTF_8));
        TransportCryptoService.CryptoEnvelope envelope = new tools.jackson.databind.ObjectMapper()
                .readValue(encrypted, TransportCryptoService.CryptoEnvelope.class);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(channel.sessionKey, "AES"),
                new GCMParameterSpec(128, B64D.decode(envelope.getIv())));
        cipher.updateAAD((requestAad + "\nresponse").getBytes(StandardCharsets.UTF_8));
        byte[] plain = cipher.doFinal(B64D.decode(envelope.getData()));

        assertThat(new String(plain, StandardCharsets.UTF_8)).isEqualTo("{\"code\":200}");
    }

    private static MockHttpServletRequest request(String timestamp, String nonce, String sessionId) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/students");
        request.setContextPath("/api");
        request.setRequestURI("/api/students");
        request.setQueryString("classId=1");
        request.addHeader(TransportCryptoService.HEADER_SESSION, sessionId);
        request.addHeader(TransportCryptoService.HEADER_TIMESTAMP, timestamp);
        request.addHeader(TransportCryptoService.HEADER_NONCE, nonce);
        return request;
    }

    /** 模拟前端：临时 EC 密钥对 + ECDH + HKDF + AES-GCM。 */
    private static final class ClientChannel {

        private final String sessionId;
        private final byte[] sessionKey;

        private ClientChannel(String sessionId, byte[] sessionKey) {
            this.sessionId = sessionId;
            this.sessionKey = sessionKey;
        }

        private static ClientChannel open(TransportCryptoService service) throws Exception {
            TransportHandshakeVO handshake = service.handshake();
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair clientPair = generator.generateKeyPair();

            TransportSessionCreateDTO dto = new TransportSessionCreateDTO();
            dto.setKeyId(handshake.getKeyId());
            dto.setClientPublicKey(B64.encodeToString(clientPair.getPublic().getEncoded()));
            TransportSessionVO session = service.createSession(dto);

            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(clientPair.getPrivate());
            agreement.doPhase(java.security.KeyFactory.getInstance("EC").generatePublic(
                    new X509EncodedKeySpec(B64D.decode(handshake.getPublicKey()))), true);
            byte[] shared = agreement.generateSecret();

            byte[] salt = MessageDigest.getInstance("SHA-256").digest(concat(
                    clientPair.getPublic().getEncoded(), B64D.decode(handshake.getPublicKey())));
            byte[] key = TransportCryptoService.hkdfSha256(shared, salt,
                    TransportCryptoService.HKDF_INFO.getBytes(StandardCharsets.UTF_8), 32);
            return new ClientChannel(session.getSessionId(), key);
        }

        private byte[] encrypt(byte[] plain, String aad) throws Exception {
            byte[] iv = new byte[12];
            java.security.SecureRandom random = new java.security.SecureRandom();
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(sessionKey, "AES"),
                    new GCMParameterSpec(128, iv));
            cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] cipherText = cipher.doFinal(plain);

            TransportCryptoService.CryptoEnvelope envelope = new TransportCryptoService.CryptoEnvelope();
            envelope.setIv(B64.encodeToString(iv));
            envelope.setData(B64.encodeToString(cipherText));
            return new tools.jackson.databind.ObjectMapper().writeValueAsBytes(envelope);
        }

        private static byte[] concat(byte[] first, byte[] second) {
            byte[] result = new byte[first.length + second.length];
            System.arraycopy(first, 0, result, 0, first.length);
            System.arraycopy(second, 0, result, first.length, second.length);
            return result;
        }
    }
}
