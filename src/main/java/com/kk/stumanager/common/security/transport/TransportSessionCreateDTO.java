package com.kk.stumanager.common.security.transport;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 会话创建入参：客户端临时公钥与会话密钥都由客户端侧生成/派生。 */
@Data
public class TransportSessionCreateDTO {

    @NotBlank(message = "缺少密钥标识")
    private String keyId;

    @NotBlank(message = "缺少客户端公钥")
    @Size(max = 512, message = "客户端公钥过长")
    private String clientPublicKey;
}
