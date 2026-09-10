package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员编辑用户入参。
 *
 * 设计约定：
 * <ul>
 *   <li>登录账号 username 不可修改（身份标识）；密码走独立的重置流程（后续课）；</li>
 *   <li>userType/userNo 身份信息、status 状态、联系方式均可维护。</li>
 * </ul>
 */
@Data
public class SysUserUpdate {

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

    /** 所属学院 ID（可空，须为正数；教师/管理岗归属，书记「本院」数据权限的依据，第 9 课增补） */
    @Min(value = 1, message = "学院ID必须为正数")
    private Long collegeId;

    /** 联系电话（可空，最长 20 字符） */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符且需符合邮箱格式） */
    @Size(max = 100, message = "邮箱最长 100 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 状态：0正常 1停用（可空，不传则不修改） */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}