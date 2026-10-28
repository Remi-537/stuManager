package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 本人修改密码入参。
 *
 * 用于首次登录强制改密与日常自助改密；原密码必须正确，新密码不能与原密码相同。
 */
@Data
public class ChangePassword {

    @NotBlank(message = "请输入原密码")
    private String oldPassword;

    @NotBlank(message = "请输入新密码")
    @Size(min = 8, max = 100, message = "新密码长度需在 8~100 位之间")
    private String newPassword;
}
