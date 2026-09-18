package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.vo.LoginCredentialVO;

/**
 * 登录传输加密业务层。
 *
 * 【分层约定】SysUserService.login() 只认「明文密码 + BCrypt 比对」，不感知传输加密；
 * 由本服务在控制器调用业务层之前把密文换成明文。好处：既有单元测试与内部调用零改动。
 */
public interface LoginSecurityService {

    /** 签发一次登录所需的公钥与一次性凭证（nonce） */
    LoginCredentialVO issueCredential();

    /**
     * 校验一次性凭证并解密登录密码。
     *
     * @param dto 登录入参（password 为密文，含 keyId/nonce）
     * @return 明文密码（调用方用完即弃，禁止日志与落库）
     */
    String resolvePlainPassword(SysUserLogin dto);
}