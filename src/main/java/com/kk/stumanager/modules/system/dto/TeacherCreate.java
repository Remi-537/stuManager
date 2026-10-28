package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

/**
 * 教师建档入参
 *
 * 教师管理新增教师用。工号即登录账号（与学生"学号即账号"同一口径）；初始密码统一为 123456，
 * 建档响应中返回（提示管理员告知本人），本人首次登录必须改密。
 */
@Data
public class TeacherCreate {

    /** 工号（必填，2~50 位）：同时作为登录账号 username 与业务编号 user_no */
    @NotBlank(message = "工号不能为空")
    @Size(min = 2, max = 50, message = "工号长度需在 2~50 位之间")
    private String userNo;

    /** 真实姓名（必填，最长 50 字符） */
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名长度不能超过 50 个字符")
    private String realName;

    /** 角色编码（必填）：dean 院长 / secretary 学工书记 / counselor 辅导员 */
    @NotBlank(message = "请选择教师角色")
    private String roleCode;

    /** 归属学院 ID（可空；院长/书记必须填，否则本院数据范围无依据） */
    private Long collegeId;

    /** 所带班级 ID（可空，仅辅导员可用）：填写后把该班级的辅导员设为这位教师；留空则不设置 */
    private Long classId;

    /** 联系电话（可空，最长 20 字符） */
    @Size(max = 20, message = "联系电话长度不能超过 20 个字符")
    private String phone;

    /** 邮箱（可空，最长 100 字符） */
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100 个字符")
    private String email;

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

    /** 账号状态（可空）：0正常 1停用，不传默认 0 */
    private Integer status;
}
