package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册入参（按约定放 dto 包，类名用动作词 Register）。
 *
 * 本课知识点（Bean Validation：JSR-380 规范 + Hibernate Validator 实现）：
 * <ul>
 *   <li>@NotBlank：非空且去掉首尾空格后长度大于 0（专用于字符串）；</li>
 *   <li>@Size：字符串/集合的长度范围；</li>
 *   <li>注解的 message 属性：校验失败时返回给前端的提示文案；</li>
 *   <li>触发方式：Controller 方法的 @RequestBody 参数上写 @Valid，Spring 自动校验，
 *       失败抛 MethodArgumentNotValidException，由全局异常处理器翻译成 Result。</li>
 * </ul>
 *
 * 三个常用注解的区别（作业第 1 题）：
 * @NotNull 只判「非 null」；@NotEmpty 判「非 null 且长度不为 0」；
 * @NotBlank 判「非 null 且去掉首尾空格后长度不为 0」。
 */
@Data
public class SysUserRegister {

    /** 登录账号（必填，3~50 位，需全局唯一） */
    @NotBlank(message = "登录账号不能为空")
    @Size(min = 3, max = 50, message = "登录账号长度需在 3~50 之间")
    private String username;

    /** 登录密码（必填，6~100 位；明文传入，入库前 BCrypt 加密） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 100, message = "密码长度需在 6~100 之间")
    private String password;

    /** 真实姓名（可空，最长 50 字符） */
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String realName;

    /** 联系电话（可空，最长 20 字符） */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符且需符合邮箱格式） */
    @Size(max = 100, message = "邮箱最长 100 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;
}