package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.KeyAgreement;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * 报文加密的服务端 EC P-256 密钥持有者。
 *
 * 客户端每次会话生成临时密钥对，用这里的服务端公钥做 ECDH；双方再经 HKDF 派生 AES-256-GCM 会话密钥。
 * 私钥/公钥都可配置（多实例与重启后稳定）。JDK 公开 API 没有"私钥标量乘基点"，因此公钥必须一起配置；
 * 启动时会用一对临时密钥做交叉自检，公私钥不配对直接启动失败，避免线上"能握手但所有请求都解不开"。
 * 两者都留空则每次启动生成一对临时密钥（单实例可用，重启后客户端会自动重新握手）。
 */
@Slf4j
@Component
public class TransportKeyHolder {

    /** 与前端约定的算法标识（下发给客户端，换算法时靠它分叉） */
    public static final String ALGORITHM = "ECDH-P256-HKDF-SHA256-AES-256-GCM";

    private final String keyId;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final byte[] publicKeySpki;
    private final String publicKeyBase64;

    public TransportKeyHolder(TransportCryptoProperties properties) {
        this.keyId = properties.getKeyId();
        if (!properties.isEnabled()) {
            this.privateKey = null;
            this.publicKey = null;
            this.publicKeySpki = null;
            this.publicKeyBase64 = null;
            return;
        }
        try {
            boolean hasPrivate = properties.getPrivateKey() != null && !properties.getPrivateKey().isBlank();
            boolean hasPublic = properties.getPublicKey() != null && !properties.getPublicKey().isBlank();
            KeyPair pair;
            if (hasPrivate != hasPublic) {
                throw new IllegalStateException("security.transport.crypto 的 private-key 与 public-key 必须同时配置"
                        + "（JDK 无法由私钥推导公钥），或同时留空以使用启动时临时密钥");
            }
            if (hasPrivate) {
                PrivateKey parsedPrivate = KeyFactory.getInstance("EC").generatePrivate(
                        new PKCS8EncodedKeySpec(decodeBase64(properties.getPrivateKey())));
                PublicKey parsedPublic = KeyFactory.getInstance("EC").generatePublic(
                        new X509EncodedKeySpec(decodeBase64(properties.getPublicKey())));
                assertKeyPairMatches(parsedPrivate, parsedPublic);
                pair = new KeyPair(parsedPublic, parsedPrivate);
            } else {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
                generator.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
                pair = generator.generateKeyPair();
                log.warn("未配置 security.transport.crypto.private-key/public-key，已生成一次性 EC 密钥对。"
                        + "重启后旧加密会话全部失效（客户端会自动重新握手）；多实例部署必须配置固定密钥。");
            }
            this.privateKey = pair.getPrivate();
            this.publicKey = pair.getPublic();
            this.publicKeySpki = publicKey.getEncoded();
            this.publicKeyBase64 = Base64.getEncoder().encodeToString(publicKeySpki);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("报文加密 EC 密钥初始化失败: " + e.getMessage(), e);
        }
    }

    /**
     * 用临时密钥对交叉验证配置的公私钥是否配对：
     * ECDH(serverPrivate, probePublic) 必须等于 ECDH(probePrivate, serverPublic)。
     */
    private static void assertKeyPairMatches(PrivateKey configuredPrivate, PublicKey configuredPublic)
            throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
        KeyPair probe = generator.generateKeyPair();
        byte[] fromPrivate = ecdh(configuredPrivate, probe.getPublic());
        byte[] fromPublic = ecdh(probe.getPrivate(), configuredPublic);
        if (!MessageDigest.isEqual(fromPrivate, fromPublic)) {
            throw new IllegalStateException("security.transport.crypto 的 private-key 与 public-key 不配对");
        }
    }

    private static byte[] ecdh(PrivateKey privateKey, PublicKey publicKey) throws GeneralSecurityException {
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(privateKey);
        agreement.doPhase(publicKey, true);
        return agreement.generateSecret();
    }

    private static byte[] decodeBase64(String value) {
        return Base64.getMimeDecoder().decode(value.replaceAll("\\s", ""));
    }

    /**
     * 用服务端私钥与客户端临时公钥做 ECDH，返回 32 字节共享密钥。
     *
     * @param clientPublicKeyBase64 客户端公钥（Base64 的 X.509/SPKI，P-256）
     * @return 32 字节共享密钥（P-256 x 坐标）
     */
    public byte[] deriveSharedSecret(String clientPublicKeyBase64) {
        if (privateKey == null) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "服务端未开启加密传输");
        }
        try {
            byte[] encoded = Base64.getDecoder().decode(clientPublicKeyBase64.trim());
            PublicKey clientKey = KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(encoded));
            if (!(clientKey instanceof ECPublicKey ecClient)) {
                throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "客户端公钥类型错误");
            }
            ECParameterSpec serverParams = ((ECPublicKey) publicKey).getParams();
            ECParameterSpec clientParams = ecClient.getParams();
            if (clientParams.getOrder() == null
                    || !clientParams.getOrder().equals(serverParams.getOrder())
                    || clientParams.getCurve().getField().getFieldSize()
                    != serverParams.getCurve().getField().getFieldSize()) {
                throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "客户端公钥曲线不匹配");
            }
            byte[] secret = ecdh(privateKey, clientKey);
            if (secret.length != 32) {
                throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "ECDH 共享密钥长度异常");
            }
            return secret;
        } catch (BusinessException e) {
            throw e;
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            log.warn("客户端公钥解析或 ECDH 失败: {}", e.getMessage());
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "客户端公钥无效");
        }
    }

    public String getKeyId() {
        return keyId;
    }

    public String getPublicKeyBase64() {
        return publicKeyBase64;
    }

    public byte[] getPublicKeySpki() {
        return publicKeySpki == null ? null : publicKeySpki.clone();
    }
}
