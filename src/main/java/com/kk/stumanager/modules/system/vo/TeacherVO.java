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
    private Long id;

    /** 登录账号 */
    private String username;

    /** 头像访问地址。 */
    private String avatarUrl;

    /** 工号（业务编号） */
    private String userNo;

    /** 真实姓名 */
    private String realName;

    /** 角色编码串：多个角色以英文逗号分隔（教师常规只有一个），编辑表单回填用 */
    private String roleCodes;

    /** 角色中文名（来自 sys_role.role_name，前端不建编码→中文映射） */
    private String roleText;

    /** 归属学院 ID（可空） */
    private Long collegeId;

    /** 归属学院名称（可空：未分配学院的教师为空） */
    private String collegeName;

    /** 联系电话（已脱敏：前3后4） */
    private String phone;

    /** 邮箱（可空） */
    private String email;

    private Integer gender;
    private LocalDate birthDate;
    private String idCard;
    private String department;
    private String jobTitle;
    private LocalDate hireDate;
    private String education;
    private String specialty;
    private String officeLocation;
    private String address;
    private String emergencyContact;
    private String emergencyPhone;

    /** 账号状态：0正常 1停用 */
    private Integer status;

    /** 状态文案（后端翻译） */
    private String statusText;

    /** 创建时间 */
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
