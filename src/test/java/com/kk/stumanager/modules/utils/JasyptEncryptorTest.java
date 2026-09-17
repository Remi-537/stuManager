package com.kk.stumanager.modules.utils;

import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class JasyptEncryptorTest {

    /**
     * 加密密钥（务必和 application.yml 中的 jasypt.encryptor.password 保持一致）
     */
    private static final String PASSWORD = "mXfnJJWUJGEUYBq50cwt2SX46q73C36MNMXBU3YGV6s=";

    /**
     * 要加密的明文（比如数据库密码）
     */
    private static final String PLAIN_TEXT = "123456";

    /**
     * 🔥 使用 JDK 17 兼容的算法（无需额外安装 JCE 策略文件）
     */
    private static final String ALGORITHM = "PBEWITHHMACSHA512ANDAES_256";

    /**
     * 创建加密解密器
     */
    private static PooledPBEStringEncryptor createEncryptor() {
        PooledPBEStringEncryptor encryptor = new PooledPBEStringEncryptor();
        SimpleStringPBEConfig config = new SimpleStringPBEConfig();
        config.setPassword(PASSWORD);
        config.setAlgorithm(ALGORITHM);
        config.setKeyObtentionIterations("1000");
        config.setPoolSize("1");
        // 🔥 关键：使用 RandomIvGenerator
        config.setIvGenerator(new org.jasypt.iv.RandomIvGenerator());
        encryptor.setConfig(config);
        return encryptor;
    }

    @Test
    public void testEncrypt() {
        PooledPBEStringEncryptor encryptor = createEncryptor();
        String encrypted = encryptor.encrypt(PLAIN_TEXT);
        System.out.println("========== 加密结果 ==========");
        System.out.println("明文: " + PLAIN_TEXT);
        System.out.println("密钥: " + PASSWORD);
        System.out.println("算法: " + ALGORITHM);
        System.out.println("密文: " + encrypted);
        System.out.println("ENC格式: ENC(" + encrypted + ")");
        System.out.println("================================");
    }

    @Test
    public void testEncryptAndDecrypt() {
        PooledPBEStringEncryptor encryptor = createEncryptor();

        String encrypted = encryptor.encrypt(PLAIN_TEXT);
        System.out.println("密文: " + encrypted);

        String decrypted = encryptor.decrypt(encrypted);
        System.out.println("解密后: " + decrypted);

        if (PLAIN_TEXT.equals(decrypted)) {
            System.out.println("✅ 加密解密流程验证通过！");
            System.out.println("请复制以下密文到配置文件中：");
            System.out.println("password: ENC(" + encrypted + ")");
        } else {
            System.out.println("❌ 加密解密验证失败！");
        }
    }
}