package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

/**
 * 教师编辑入参
 *
 * 全字段可选：只覆盖提交上来的非 null 字段（工号与登录账号不可改，故不在本 DTO 内）。
 * 教师本人改自己的资料时，服务端只放行手机号与邮箱两个字段，其余一律忽略。
 */
@Data
public class TeacherUpdate {

    /** 管理员可修改登录账号；教师本人不可修改。 */
    @jakarta.validation.constraints.Size(max = 50, message = "登录账号最长 50 个字符")
    private String username;

    /** 管理员可重置密码；不回显旧密码。 */
    @jakarta.validation.constraints.Size(min = 6, max = 100, message = "密码长度需在 6~100 位之间")
    private String password;

    /** 真实姓名（可空，最长 50 字符） */
    @Size(max = 50, message = "姓名长度不能超过 50 个字符")
    private String realName;

    /** 角色编码（可空）：dean / secretary / counselor；不传表示不改角色 */
    private String roleCode;

    /** 归属学院 ID（可空） */
    private Long collegeId;

    /** 联系电话（可空，最长 20 字符；回显的脱敏值会被服务端识别并跳过） */
    @Size(max = 20, message = "联系电话长度不能超过 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符） */
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100 个字符")
    private String email;

    /** 工号 */
    private String userNo;
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期 */
    private LocalDate birthDate;
    /** 入职日期 */
    @Size(max = 18) private String idCard;
    @Size(max = 100) private String department;
    @Size(max = 50) private String jobTitle;
    private LocalDate hireDate;
    /** 紧急联系电话 */
    /** 联系地址 */
    @Size(max = 50) private String education;
    @Size(max = 100) private String specialty;
    @Size(max = 100) private String officeLocation;
    @Size(max = 200)
    private String address;
    @Size(max = 50) private String emergencyContact;
    @Size(max = 20)
    /** 紧急联系电话 */
    private String emergencyPhone;

    /** 账号状态（可空）：0正常 1停用 */
    private Integer status;
}
