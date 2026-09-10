package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录入参（放 dto 包，类名用动作词 Login，不带 DTO 后缀）。
 */
@Data
public class SysUserLogin {

    /** 登录账号（必填） */
    @NotBlank(message = "登录账号不能为空")
    private String username;

    /** 登录密码（必填，明文传入，服务端 BCrypt 比对） */
    @NotBlank(message = "密码不能为空")
    private String password;
}
