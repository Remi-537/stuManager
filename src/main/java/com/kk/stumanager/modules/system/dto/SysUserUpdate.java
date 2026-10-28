package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

/**
 * 管理员编辑用户入参。
 *
 * 设计约定：
 * - 登录账号 username 可修改（须全局唯一，重复时 400）；密码走独立的重置流程（重置后强制本人改密）；
 * - userType/userNo 身份信息、status 状态、联系方式均可维护。
 */
@Data
public class SysUserUpdate {

    /** 登录账号（管理员编辑时可修改，必须唯一）。 */
    @Size(min = 3, max = 50, message = "登录账号长度需在 3~50 个字符之间")
    private String username;

    /** 新密码（管理员重置时填写；不回显旧密码）。 */
    @Size(min = 6, max = 100, message = "密码长度需在 6~100 位之间")
    private String password;

    /** 真实姓名（可空，最长 50 字符） */
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String realName;

    /** 用户身份：1教师/管理岗 2学生（可空，不传则不修改） */
    @Min(value = 1, message = "用户身份只能为 1 或 2")
    @Max(value = 2, message = "用户身份只能为 1 或 2")
    private Integer userType;

    /** 业务编号：学生=学号，教师=工号（可空，最长 50 字符） */
    @Size(max = 50, message = "业务编号最长 50 个字符")
    private String userNo;

    /** 所属学院 ID（可空，须为正数；教师/管理岗归属，书记「本院」数据范围的依据） */
    @Min(value = 1, message = "学院ID必须为正数")
    private Long collegeId;

    /** 联系电话（可空，最长 20 字符） */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符且需符合邮箱格式） */
    @Size(max = 100, message = "邮箱最长 100 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 头像地址（内部更新字段）。 */
    @Size(max = 500, message = "头像地址过长")
    private String avatarUrl;

    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期 */
    private LocalDate birthDate;
    @Size(max = 18, message = "身份证号最长18位")
    /** 身份证号，响应时脱敏 */
    private String idCard;
    /** 入职日期 */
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

    /** 状态：0正常 1停用（可空，不传则不修改） */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
