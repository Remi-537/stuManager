package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 管理员新增用户入参。
 *
 * 【与 SysUserRegister 的区别】
 *   register 是"自助注册"：只给账号密码，身份固定学生（userType=2），公开接口；
 *   create  是"管理员建号"：可指定身份（学生/老师）、归属学院、初始角色，
 *   且必须带 system:user:add 权限。**同一个"建用户"动作，两种入口、两套入参**，
 *   所以用两个 DTO 而不是加字段复用（避免自助注册能传 userType 提权）。
 */
@Data
public class SysUserCreate {

    /** 登录账号（必填，3~50 位，全局唯一） */
    /** 业务字段：username */
    @NotBlank(message = "登录账号不能为空")
    @Size(min = 3, max = 50, message = "登录账号长度需在 3~50 之间")
    private String username;

    /** 初始密码（必填，6~100 位；明文传入，Service 用 BCrypt 加密后入库） */
    /** 业务字段：password */
    @NotBlank(message = "初始密码不能为空")
    @Size(min = 6, max = 100, message = "密码长度需在 6~100 之间")
    private String password;

    /** 真实姓名（可空，最长 50 字符） */
    /** 业务字段：realName */
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String realName;

    /** 用户身份：1教师 2学生（可空，不传默认 1） */
    /** 业务字段：userType */
    @Min(value = 1, message = "用户身份不合法")
    private Integer userType;

    /** 工号/学号（可空，最长 50 字符） */
    /** 工号 */
    @Size(max = 50, message = "工号/学号最长 50 个字符")
    private String userNo;

    /** 归属学院 ID（可空；教师数据范围依赖此字段；学生建档时会按班级所属学院自动覆盖） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 学生班级 ID（仅 userType=2 时生效；可空=未分班） */
    private Long classId;

    /** 联系电话（可空，最长 20 字符） */
    /** 联系电话，响应时脱敏 */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符且需符合邮箱格式） */
    /** 电子邮箱 */
    @Size(max = 100, message = "邮箱最长 100 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 初始角色 ID 列表（可空；传了就覆盖式绑定，不传则建一个无角色账号） */
    /** 业务字段：roleIds */
    private List<Long> roleIds;

    /** 账号状态：0正常 1停用（可空，不传默认 0） */
    /** 状态编码，按当前业务字典取值 */
    @Min(value = 0, message = "账号状态不合法")
    private Integer status;
}
