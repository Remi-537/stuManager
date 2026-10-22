package com.kk.stumanager.modules.system.vo;

import lombok.Data;

/**
 * 登录加密凭证出参
 *
 * 登录前由前端调用取一次：拿到公钥与一次性 nonce，用公钥加密密码后随 nonce 一起提交登录。
 * 本对象不含任何私密信息（公钥与随机串本来就是公开的），因此该接口无需登录。
 */
@Data
public class LoginCredentialVO {

    /** 密钥标识：登录时必须原样回传，服务端据此判断前端用的是哪一把公钥 */
    /** 业务字段：keyId */
    private String keyId;

    /** 加密算法标识（当前恒为 RSA-OAEP-SHA256，供前端与将来兼容分叉使用） */
    /** 业务字段：algorithm */
    private String algorithm;

    /** RSA 公钥（Base64 编码的 X.509/SPKI DER），前端 importKey("spki") 用 */
    /** 业务字段：publicKey */
    private String publicKey;

    /** 一次性登录凭证（只能用一次，且必须在有效期内） */
    /** 业务字段：nonce */
    private String nonce;

    /** nonce 有效期（秒）。前端不据此计时判定，仅作展示与超时预期用 */
    /** 业务字段：expireSeconds */
    private Integer expireSeconds;
}
