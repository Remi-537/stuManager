package com.kk.stumanager.modules.system.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 登录传输加密配置（对应 application.yml 的 security.login.crypto 配置节）。
 *
 * 设计约束（@ConfigurationProperties 松散绑定，与 file.* 同一套写法）：
 *   - private-key ↔ security.login.crypto.private-key；
 *   - YAML 里的 ${ENV:默认} 与 Jasypt ENC() 在 Environment 层就已解析完，本类只声明类型；
 *   - 必须 @Component，否则注解读了也白读（扫描不到就不生效）。
 *
 * 【为什么要"传输加密"这一层】数据库里存的是 BCrypt 摘要（不可逆），但请求体里的密码是明文；
 * 一旦部署到非 HTTPS 环境、或链路上有反向代理/日志采集落盘，明文密码就会泄露。
 * 本层保证：明文密码只存在于浏览器内存与服务端方法栈中，网络与日志里只有 RSA 密文。
 */
@Data
@Component
@ConfigurationProperties(prefix = "security.login.crypto")
public class LoginCryptoProperties {

    /** 总开关：true=登录密码必须加密传输（生产）；false=兼容明文（仅限本地调试与既有单测） */
    private boolean enabled = true;

    /** RSA 私钥（Base64 编码的 PKCS#8），建议用 Jasypt ENC() 包裹；留空则启动时临时生成一对（重启即换钥） */
    private String privateKey = "";

    /** 密钥标识：随公钥下发、登录时回传，为将来"双密钥并行轮换"留位 */
    private String keyId = "login-rsa-1";

    /** 一次性登录凭证（nonce）有效期秒数。太小会让慢网络用户频繁重取，太大扩大重放窗口 */
    private int challengeTtlSeconds = 60;

    /** 解密后的明文密码长度上限（防御：拿到私钥的人构造超大明文撑爆内存/日志） */
    private int maxPasswordLength = 100;
}