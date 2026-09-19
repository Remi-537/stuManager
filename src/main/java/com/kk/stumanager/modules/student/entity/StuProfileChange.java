package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 学生个人信息变更申请。正式档案在审核通过前保持不变。 */
@Data
public class StuProfileChange {
    private Long id;
    private Long studentId;
    private String name;
    private Integer gender;
    private LocalDate birthDate;
    private String idCard;
    private String phone;
    private String email;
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
    private Integer status;
    private Long reviewerId;
    private String reviewRemark;
    private LocalDateTime submitTime;
    private LocalDateTime reviewTime;
}
