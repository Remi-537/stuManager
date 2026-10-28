package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 用户实体类：与 sys_user 表一一对应。
 *
 * Lombok @Data：编译期生成 getter/setter/toString/equals/hashCode，Jackson 转 JSON 依赖 getter。
 * 字段类型对应：BIGINT→Long、VARCHAR→String、TINYINT→Integer、DATETIME→LocalDateTime。
 */
@Data
public class SysUser {

    /** 主键 ID */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 登录密码（BCrypt 密文存储） */
    private String password;

    /** 真实姓名 */
    private String realName;

    /** 用户身份：1教师/管理岗 2学生（学生管理员本质是学生=2） */
    private Integer userType;

    /** 业务编号：学生=学号，教师/管理岗=工号（全局唯一） */
    private String userNo;

    /** 所属学院 ID（教师/管理岗归属；书记「本院」数据范围的来源） */
    private Long collegeId;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 头像访问地址（文件服务返回的地址）。 */
    private String avatarUrl;

    /** 教师性别：0未知、1男、2女。 */
    private Integer gender;
    /** 教师出生日期。 */
    private LocalDate birthDate;
    /** 教师身份证号，接口出参统一脱敏。 */
    private String idCard;
    /** 所属系部或教研室。 */
    private String department;
    /** 职称。 */
    private String jobTitle;
    /** 入职日期。 */
    private LocalDate hireDate;
    /** 最高学历。 */
    private String education;
    /** 专业方向。 */
    private String specialty;
    /** 办公地点。 */
    private String officeLocation;
    /** 通讯地址。 */
    private String address;
    /** 紧急联系人。 */
    private String emergencyContact;
    /** 紧急联系电话。 */
    private String emergencyPhone;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 是否必须修改密码：0否 1是（新建账号/管理员重置后强制本人改密） */
    private Integer mustChangePassword;

    /** 逻辑删除：0正常 1已删除（回收站，不可登录、列表默认隐藏） */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
