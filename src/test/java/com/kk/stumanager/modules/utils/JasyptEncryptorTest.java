package com.kk.stumanager.modules.utils;

import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** 验证加密配置可往返解密；测试密钥随机生成，不输出密钥或明文。 */
class JasyptEncryptorTest {
    private static final String PASSWORD = JasyptKeyGenerator.generateSecureKey();
    private static final String PLAIN_TEXT = "123456";
    private static final String ALGORITHM = "PBEWITHHMACSHA512ANDAES_256";

    private static PooledPBEStringEncryptor createEncryptor() {
        PooledPBEStringEncryptor encryptor = new PooledPBEStringEncryptor();
        SimpleStringPBEConfig config = new SimpleStringPBEConfig();
        config.setPassword(PASSWORD);
        config.setAlgorithm(ALGORITHM);
        config.setKeyObtentionIterations("1000");
        config.setPoolSize("1");
        config.setIvGenerator(new org.jasypt.iv.RandomIvGenerator());
        encryptor.setConfig(config);
        return encryptor;
    }

    @Test
    void encryptAndDecrypt() {
        PooledPBEStringEncryptor encryptor = createEncryptor();
        String encrypted = encryptor.encrypt(PLAIN_TEXT);
        assertNotEquals(PLAIN_TEXT, encrypted);
        assertEquals(PLAIN_TEXT, encryptor.decrypt(encrypted));
    }
}
