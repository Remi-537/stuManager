package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.security.LoginChallengeStore;
import com.kk.stumanager.common.security.RsaLoginKeyHolder;
import com.kk.stumanager.modules.system.config.LoginCryptoProperties;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.service.LoginSecurityService;
import com.kk.stumanager.modules.system.vo.LoginCredentialVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 登录传输加密实现。
 *
 * 【一次登录的两个请求】
 *   ① GET  /auth/login/credential → {keyId, publicKey, nonce}
 *   ② POST /auth/login            → {username, password=用①的公钥加密的密文, keyId, nonce}
 *   ③ 本服务：核对 keyId → 解密 → 消费 nonce（一次性）→ 把明文交给 SysUserService.login()
 *
 * 【校验顺序为什么是"先解密后消费 nonce"】
 *   反过来会让攻击者拿任意随机串批量烧掉别人正在用的 nonce（DoS 面）；
 *   先用私钥做一次非对称运算当"准入门票"，伪造成本极高。
 */
@Slf4j
@Service
public class LoginSecurityServiceImpl implements LoginSecurityService {

    private final LoginCryptoProperties properties;
    private final RsaLoginKeyHolder keyHolder;
    private final LoginChallengeStore challengeStore;

    public LoginSecurityServiceImpl(LoginCryptoProperties properties,
                                    RsaLoginKeyHolder keyHolder,
                                    LoginChallengeStore challengeStore) {
        this.properties = properties;
        this.keyHolder = keyHolder;
        this.challengeStore = challengeStore;
    }

    @Override
    public LoginCredentialVO issueCredential() {
        LoginCredentialVO vo = new LoginCredentialVO();
        if (!properties.isEnabled()) {
            // 关闭加密时下发空公钥：前端据此走明文分支，不会出现"用空公钥加密 → 必然登录失败"
            vo.setKeyId(null);
            vo.setAlgorithm("PLAINTEXT");
            vo.setPublicKey(null);
            vo.setNonce(null);
            vo.setExpireSeconds(0);
            return vo;
        }
        vo.setKeyId(keyHolder.getKeyId());
        vo.setAlgorithm(RsaLoginKeyHolder.ALGORITHM);
        vo.setPublicKey(keyHolder.getPublicKeyBase64());
        vo.setNonce(challengeStore.issue());
        vo.setExpireSeconds(properties.getChallengeTtlSeconds());
        return vo;
    }

    @Override
    public String resolvePlainPassword(SysUserLogin dto) {
        if (!properties.isEnabled()) {
            log.warn("登录传输加密处于关闭状态（security.login.crypto.enabled=false），本次密码为明文提交，仅限本地调试");
            return dto.getPassword();
        }
        // keyId 不符 = 前端持有的是上一把公钥（服务端重启/换钥）。给可恢复错误，前端会自动重取凭证重试一次
        if (dto.getKeyId() == null || !dto.getKeyId().equals(keyHolder.getKeyId())) {
            log.warn("登录密钥标识不匹配，前端需重新获取公钥");
            throw new BusinessException(ErrorCode.LOGIN_CREDENTIAL_INVALID);
        }
        String plain = keyHolder.decrypt(dto.getPassword(), properties.getMaxPasswordLength());
        challengeStore.consume(dto.getNonce());
        return plain;
    }
}