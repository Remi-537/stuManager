package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册入参
 *
 * 校验注解：@NotBlank 非空且去首尾空格后长度大于 0（专用于字符串）；@Size 字符串/集合长度范围。
 * 校验失败由全局异常处理器翻译成 Result 返回前端。
 */
@Data
public class SysUserRegister {

    /** 登录账号（必填，3~50 位，需全局唯一） */
    /** 业务字段：username */
    @NotBlank(message = "登录账号不能为空")
    @Size(min = 3, max = 50, message = "登录账号长度需在 3~50 之间")
    private String username;

    /** 登录密码（必填，6~100 位；明文传入，入库前 BCrypt 加密） */
    /** 业务字段：password */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 100, message = "密码长度需在 6~100 之间")
    private String password;

    /** 真实姓名（可空，最长 50 字符） */
    /** 业务字段：realName */
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String realName;

    /** 联系电话（可空，最长 20 字符） */
    /** 联系电话，响应时脱敏 */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符且需符合邮箱格式） */
    /** 电子邮箱 */
    @Size(max = 100, message = "邮箱最长 100 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;
}
