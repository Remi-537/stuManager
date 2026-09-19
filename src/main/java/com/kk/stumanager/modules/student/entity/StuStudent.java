package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学生档案实体：与 stu_student 表一一对应（手写 SQL 风格）。
 *
 * 第 9 课新知识点：
 * ① user_id 挂登录账号（一学生一账号），学号不重复存储——唯一主权在 sys_user.user_no（素材 3.3）；
 * ② class_id 挂班级（可空=未分班），班级/学院/专业名称靠 JOIN 带出（见 StuStudentVO）。
 */
@Data
public class StuStudent {

    /** 主键 ID（自增） */
    private Long id;

    /** 登录账号 ID（→sys_user.id，一学生一账号） */
    private Long userId;

    /** 姓名 */
    private String name;

    /** 性别：0未知 1男 2女 */
    private Integer gender;

    /** 出生日期 */
    private LocalDate birthDate;

    /** 身份证号（接口输出脱敏） */
    private String idCard;

    /** 联系电话 */
    private String phone;

    /** 籍贯 */
    private String nativePlace;
    private String formerName;
    private String englishName;
    private String nationality;
    private String politicalStatus;
    private java.time.LocalDate politicalJoinDate;
    private String householdAddress;
    private String bloodType;
    private String studentCategory;
    private java.time.LocalDate enrollmentDate;
    private String educationLevel;
    private String studyLength;
    private String enrollmentType;
    private String contactAddress;
    private String homePhone;
    private String postalCode;
    private String qq;
    private String maritalStatus;
    private java.math.BigDecimal heightCm;
    private java.math.BigDecimal weightKg;
    private String healthStatus;
    private String religion;
    private String sourceProvince;
    private String highSchool;
    private String candidateNo;

    /** 所在班级 ID（→edu_class.id；NULL=未分班） */
    private Long classId;

    /** 入学年份，如 2024 */
    private String enrollYear;

    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍 */
    private Integer status;

    /** 宿舍楼 */
    private String dormBuilding;

    /** 宿舍号 */
    private String dormRoom;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
