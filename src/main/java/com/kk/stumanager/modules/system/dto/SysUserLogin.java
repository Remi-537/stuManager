package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录入参
 *
 * 【传输加密】password 不再是明文，而是前端用 /auth/login/credential 下发的 RSA 公钥
 * 加密后的 Base64 密文；keyId 与 nonce 用于「用哪把公钥解」与「这次提交是不是一次性的」。
 * 明文只在服务端方法栈里短暂存在，不落库、不打日志。
 */
@Data
public class SysUserLogin {

    /** 登录账号（必填）：支持 用户名 或 学号/工号 双通道 */
    /** 业务字段：username */
    @NotBlank(message = "登录账号不能为空")
    private String username;

    /** 登录密码（必填）：RSA-OAEP 密文（Base64）；加密开关关闭时为明文（仅本地调试） */
    /** 业务字段：password */
    @NotBlank(message = "密码不能为空")
    private String password;

    /**
     * 密钥标识（取凭证接口返回的 keyId，原样回传）
     *
     * 加密登录时填写凭证接口返回的密钥标识；关闭加密时可空。
     */
    /** 业务字段：keyId */
    private String keyId;

    /** 一次性登录凭证（取凭证接口返回的 nonce）；缺失/过期/已用过都会被判为凭证失效 */
    /** 业务字段：nonce */
    private String nonce;

    /** 是否记住我：true 写持久 Cookie，false 写浏览器会话 Cookie。 */
    /** 业务字段：rememberMe */
    private Boolean rememberMe;
}
