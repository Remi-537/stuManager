package com.kk.stumanager.modules.student.vo;

import com.kk.stumanager.modules.student.entity.StuStudent;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学生档案响应模型
 *
 * 学生档案出参。username/userNo（账号信息）与 className/collegeName/majorName（班级链信息）
 * 由查询一次性带出；身份证号、手机号在出参时统一脱敏。
 */
@Data
public class StuStudentVO {

    /** 学生档案 ID */
    private Long id;
    /** 登录账号 ID，一学生一账号 */
    private Long userId;

    /** 登录账号。联表带出，未关联时为 null */
    private String username;

    /** 学号。联表带出，未关联时为 null */
    private String userNo;
    /** 头像访问地址。 */
    private String avatarUrl;
    /** 电子邮箱，来自登录账号。 */
    private String email;

    /** 姓名 */
    private String name;
    /** 性别：0未知 1男 2女 */
    private Integer gender;
    /** 出生日期：格式 yyyy-MM-dd；可为 null */
    private LocalDate birthDate;

    /** 身份证号。已脱敏：前4后4；可为 null */
    private String idCard;

    /** 联系电话。已脱敏：前3后4；可为 null */
    private String phone;
    /** 籍贯；可为 null */
    private String nativePlace;
    private String formerName;
    private String englishName;
    private String nationality;
    private String politicalStatus;
    private LocalDate politicalJoinDate;
    private String householdAddress;
    private String bloodType;
    private String studentCategory;
    private LocalDate enrollmentDate;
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
    /** 所在班级 ID；为 null 表示未分班 */
    private Long classId;

    /** 班级名称。联表带出，未关联时为 null */
    private String className;

    /** 所属学院 ID，取自所关联班级；未分班时为 null */
    private Long collegeId;

    /** 学院名称。联表带出，未关联时为 null */
    private String collegeName;

    /** 所属专业 ID，取自所关联班级；未分班时为 null */
    private Long majorId;

    /** 专业名称。联表带出，未关联时为 null */
    private String majorName;

    /** 入学年份：格式 yyyy，如 2024；可为 null */
    private String enrollYear;
    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍 */
    private Integer status;
    /** 宿舍楼；可为 null */
    private String dormBuilding;
    /** 宿舍号；可为 null */
    private String dormRoom;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

    /**
     * 实体转 VO
     *
     * 基础字段直接拷贝，联表字段在查询时已映射到同名属性。
     */
    public static StuStudentVO from(StuStudent student) {
        StuStudentVO vo = new StuStudentVO();
        BeanUtils.copyProperties(student, vo);
        return vo;
    }
}
