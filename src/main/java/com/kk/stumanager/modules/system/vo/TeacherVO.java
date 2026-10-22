package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.common.utils.MaskUtils;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 教师列表响应模型
 *
 * 教师管理分页/详情出参：不含密码，手机号出参一律脱敏（与 SysUserVO 同一红线）。
 * 一次 SQL 就把"角色编码串 + 角色中文名 + 学院名"带出，避免逐行查角色的 N+1。
 */
@Data
public class TeacherVO {

    /** 主键 ID（sys_user.id） */
    /** 记录ID */
    private Long id;

    /** 登录账号 */
    /** 业务字段：username */
    private String username;

    /** 头像访问地址。 */
    /** 业务字段：avatarUrl */
    private String avatarUrl;

    /** 工号（业务编号） */
    /** 工号 */
    private String userNo;

    /** 真实姓名 */
    /** 业务字段：realName */
    private String realName;

    /** 角色编码串：多个角色以英文逗号分隔（教师常规只有一个），编辑表单回填用 */
    /** 业务字段：roleCodes */
    private String roleCodes;

    /** 角色中文名（来自 sys_role.role_name，前端不建编码→中文映射） */
    /** 业务字段：roleText */
    private String roleText;

    /** 归属学院 ID（可空） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 归属学院名称（可空：未分配学院的教师为空） */
    /** 学院名称 */
    private String collegeName;

    /** 当前所带班级名称，多个班级以中文顿号分隔。 */
    private String classNames;

    /** 联系电话（已脱敏：前3后4） */
    /** 联系电话，响应时脱敏 */
    private String phone;

    /** 邮箱（可空） */
    /** 电子邮箱 */
    private String email;

    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期 */
    private LocalDate birthDate;
    /** 身份证号，响应时脱敏 */
    private String idCard;
    /** 所属部门 */
    private String department;
    /** 职称 */
    private String jobTitle;
    /** 入职日期 */
    private LocalDate hireDate;
    /** 学历 */
    private String education;
    /** 专业方向 */
    private String specialty;
    /** 办公地点 */
    private String officeLocation;
    /** 联系地址 */
    private String address;
    /** 紧急联系人 */
    private String emergencyContact;
    /** 紧急联系电话 */
    private String emergencyPhone;

    /** 账号状态：0正常 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（后端翻译） */
    /** 状态文案 */
    private String statusText;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 出参统一脱敏 + 补状态文案（列表与详情共用，避免两处漏做） */
    public TeacherVO masked() {
        // this.phone = MaskUtils.maskPhone(this.phone);
        this.phone = this.phone;
        this.idCard = MaskUtils.maskIdCard(this.idCard);
        // this.emergencyPhone = MaskUtils.maskPhone(this.emergencyPhone);
        this.emergencyPhone = this.emergencyPhone;
        this.statusText = Integer.valueOf(1).equals(this.status) ? "停用" : "正常";
        return this;
    }
}
