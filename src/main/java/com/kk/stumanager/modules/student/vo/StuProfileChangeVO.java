package com.kk.stumanager.modules.student.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 个人信息变更申请展示模型。 */
@Data
public class StuProfileChangeVO {
    /** 记录ID */
    private Long id;
    /** 学生档案ID */
    private Long studentId;
    /** 学号 */
    private String studentNo;
    /** 学生姓名 */
    private String studentName;
    /** 班级名称 */
    private String className;
    /** 姓名 */
    private String name;
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期 */
    private LocalDate birthDate;
    /** 身份证号，响应时脱敏 */
    private String idCard;
    /** 联系电话，响应时脱敏 */
    private String phone;
    /** 电子邮箱 */
    private String email;
    /** 籍贯 */
    private String nativePlace;
    /** 曾用名 */
    private String formerName;
    /** 英文名 */
    private String englishName;
    /** 民族 */
    private String nationality;
    /** 政治面貌 */
    private String politicalStatus;
    /** 加入党团日期 */
    private LocalDate politicalJoinDate;
    /** 户籍地址 */
    private String householdAddress;
    /** 血型 */
    private String bloodType;
    /** 学生类别 */
    private String studentCategory;
    /** 入学日期 */
    private LocalDate enrollmentDate;
    /** 学历层次 */
    private String educationLevel;
    /** 学制 */
    private String studyLength;
    /** 入学方式 */
    private String enrollmentType;
    /** 联系地址 */
    private String contactAddress;
    /** 家庭电话 */
    private String homePhone;
    /** 邮政编码 */
    private String postalCode;
    /** QQ号码 */
    private String qq;
    /** 婚姻状况 */
    private String maritalStatus;
    /** 身高，单位厘米 */
    private java.math.BigDecimal heightCm;
    /** 体重，单位千克 */
    private java.math.BigDecimal weightKg;
    /** 健康状况 */
    private String healthStatus;
    /** 宗教信仰 */
    private String religion;
    /** 生源省份 */
    private String sourceProvince;
    /** 毕业中学 */
    private String highSchool;
    /** 考生号 */
    private String candidateNo;
    /** 审核状态：0待审核、1通过、2驳回 */
    private Integer status;
    /** 状态文案 */
    private String statusText;
    /** 审核意见 */
    private String reviewRemark;
    /** 提交时间 */
    private LocalDateTime submitTime;
    /** 审核时间 */
    private LocalDateTime reviewTime;
}
