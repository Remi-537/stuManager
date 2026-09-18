package com.kk.stumanager.common.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

/**
 * 登录用 RSA 密钥对持有者：公钥下发给前端加密，私钥只在服务端解密。
 *
 * 【知识点：为什么选 RSA-OAEP + SHA-256】
 *   - 浏览器 Web Crypto API 原生支持 RSA-OAEP，前端零依赖（本项目不引第三方加密库）；
 *   - OAEP 是**随机化**填充：同一密码两次加密的密文不同，密文不能当"密码等价物"长期重放；
 *   - 旧写法 PKCS#1 v1.5 存在 Bleichenbacher 类 padding-oracle 风险，
 *     "RSA/ECB/PKCS1Padding" 一律不要用；
 *   - ★ 本项目实测过的坑：JCE 里 "OAEPWithSHA-256AndMGF1Padding" 的 **MGF1 默认用 SHA-1**，
 *     而浏览器 RSA-OAEP 的 MGF1 跟随 hash=SHA-256。两侧必须显式对齐，
 *     否则前端"加密成功"、后端必抛 BadPaddingException，且报错信息看不出原因。
 *
 * 【密钥来源】配置了 security.login.crypto.private-key 就用它（多实例、重启后密钥稳定）；
 * 未配置则启动时随机生成 2048 位（开发方便，重启换钥）。前端每次登录都先取公钥再加密，
 * 因此换钥不会造成失败；代价是**不能离线预加密**，这是有意的安全取舍。
 */
@Slf4j
@Component
public class RsaLoginKeyHolder {

    /** 与前端约定的算法标识（下发给前端；将来换算法靠它做兼容分叉） */
    public static final String ALGORITHM = "RSA-OAEP-SHA256";

    private static final String TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";

    /** 显式指定 MGF1 也用 SHA-256，与浏览器 Web Crypto 对齐（见类注释 ★） */
    private static final OAEPParameterSpec OAEP_SPEC = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private final String keyId;
    private final RSAPublicKey publicKey;
    private final RSAPrivateKey privateKey;
    private final String publicKeyBase64;

    public RsaLoginKeyHolder(LoginCryptoProperties properties) {
        this.keyId = properties.getKeyId();
        RSAPublicKey pub;
        RSAPrivateKey priv;
        try {
            if (properties.getPrivateKey() != null && !properties.getPrivateKey().isBlank()) {
                // 配置提供私钥：Base64(PKCS#8) → RSAPrivateKey；公钥由私钥推导（少配一项，杜绝两侧不匹配）
                priv = (RSAPrivateKey) KeyFactory.getInstance("RSA")
                        .generatePrivate(new PKCS8EncodedKeySpec(decodeKey(properties.getPrivateKey())));
                pub = selfCheck(priv);
            } else {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                // 2048 位：OAEP-SHA256 单块最多加密 190 字节，装一句密码绰绰有余；4096 只会拖慢启动
                generator.initialize(2048);
                KeyPair pair = generator.generateKeyPair();
                priv = (RSAPrivateKey) pair.getPrivate();
                pub = (RSAPublicKey) pair.getPublic();
                log.warn("未配置 security.login.crypto.private-key，已生成一次性密钥对（重启即换钥）。"
                        + "生产环境请配置 Jasypt ENC() 包裹的 PKCS#8 私钥。");
            }
        } catch (Exception e) {
            // 私钥格式错误属于"启动即失败"的部署问题：绝不静默退回明文传输（fail fast > fail open）
            throw new IllegalStateException(
                    "登录 RSA 密钥初始化失败，请检查 security.login.crypto.private-key（Base64 PKCS#8）", e);
        }
        this.privateKey = priv;
        this.publicKey = pub;
        this.publicKeyBase64 = Base64.getEncoder().encodeToString(pub.getEncoded());
        log.info("登录加密密钥就绪: keyId={}, modulusBits={}", keyId, pub.getModulus().bitLength());
    }

    /** 密钥标识（前端登录时原样回传，为"双密钥并行轮换"留位） */
    public String getKeyId() {
        return keyId;
    }

    /** 公钥（Base64 的 X.509/SPKI DER）：前端 crypto.subtle.importKey("spki", ...) 直接可用 */
    public String getPublicKeyBase64() {
        return publicKeyBase64;
    }

    /**
     * 解密前端用本公钥加密的密文。
     *
     * @param base64Cipher Base64 密文（前端 RSA-OAEP 加密结果）
     * @param maxLength    明文长度上限（防御：即便私钥泄露也无法用超长明文撑爆内存）
     * @return 明文密码。调用方用完即弃：不落库、不打日志、不写进任何返回体
     */
    public String decrypt(String base64Cipher, int maxLength) {
        if (base64Cipher == null || base64Cipher.isBlank()) {
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
        try {
            byte[] cipherBytes = Base64.getDecoder().decode(base64Cipher.trim());
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, privateKey, OAEP_SPEC);
            String plain = new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
            if (plain.isEmpty() || plain.length() > maxLength) {
                throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
            }
            return plain;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 只记异常类型：密文、明文、私钥都不得进日志；对外统一一句"凭证失效"，不区分失败原因
            log.warn("登录密码解密失败（密文损坏或密钥不匹配）: {}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
    }

    /** Base64 解码：容忍配置里被折行、或连带粘贴了 PEM 头尾（复制粘贴最常见的部署事故） */
    private static byte[] decodeKey(String base64) {
        String cleaned = base64.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(cleaned);
    }

    /** 由私钥推导公钥，并做一次"公钥加密→私钥解密"自检：配置错在启动阶段就暴露，而不是等用户登录失败 */
    private static RSAPublicKey selfCheck(RSAPrivateKey priv) throws Exception {
        RSAPrivateCrtKey crt = (RSAPrivateCrtKey) priv;
        PublicKey generated = KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
        RSAPublicKey pub = (RSAPublicKey) generated;

        Cipher encrypt = Cipher.getInstance(TRANSFORMATION);
        encrypt.init(Cipher.ENCRYPT_MODE, pub, OAEP_SPEC);
        byte[] probeCipher = encrypt.doFinal("probe".getBytes(StandardCharsets.UTF_8));

        Cipher decrypt = Cipher.getInstance(TRANSFORMATION);
        decrypt.init(Cipher.DECRYPT_MODE, priv, OAEP_SPEC);
        String back = new String(decrypt.doFinal(probeCipher), StandardCharsets.UTF_8);
        if (!"probe".equals(back)) {
            throw new IllegalStateException("登录 RSA 密钥自检未通过（公私钥不配对）");
        }
        return pub;
    }
}