package com.kk.stumanager.modules.utils;

import java.security.SecureRandom;
import java.util.Base64;

public class JasyptKeyGenerator {

    /**
     * 生成安全随机密钥（32字节，Base64编码）
     * 长度：32字节 = 256位，足够安全
     */
    public static String generateSecureKey() {
        byte[] keyBytes = new byte[32];
        new SecureRandom().nextBytes(keyBytes);
        return Base64.getEncoder().encodeToString(keyBytes);
    }

    /**
     * 生成指定长度的十六进制密钥
     */
    public static String generateHexKey(int length) {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(Integer.toHexString(random.nextInt(16)));
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        // 生成一个安全的密钥
        System.out.println("Base64格式密钥: " + generateSecureKey());
        System.out.println("Hex格式密钥: " + generateHexKey(32));
    }
}