package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/** 学生提交的个人信息变更内容。 */
@Data
public class StuProfileChangeSubmit {
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String name;
    @Min(value = 0, message = "性别只能为 0/1/2")
    @Max(value = 2, message = "性别只能为 0/1/2")
    private Integer gender;
    private LocalDate birthDate;
    @Size(max = 18, message = "身份证号最长 18 位")
    private String idCard;
    @Size(max = 20, message = "联系电话最长 20 个字符")
    private String phone;
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱最长 100 个字符")
    private String email;
    @Size(max = 100, message = "籍贯最长 100 个字符")
    private String nativePlace;
    @Size(max = 50) private String formerName;
    @Size(max = 100) private String englishName;
    @Size(max = 30) private String nationality;
    @Size(max = 50) private String politicalStatus;
    private LocalDate politicalJoinDate;
    @Size(max = 200) private String householdAddress;
    @Size(max = 10) private String bloodType;
    @Size(max = 50) private String studentCategory;
    private LocalDate enrollmentDate;
    @Size(max = 30) private String educationLevel;
    @Size(max = 20) private String studyLength;
    @Size(max = 50) private String enrollmentType;
    @Size(max = 200) private String contactAddress;
    @Size(max = 20) private String homePhone;
    @Size(max = 10) private String postalCode;
    @Size(max = 20) private String qq;
    @Size(max = 20) private String maritalStatus;
    private java.math.BigDecimal heightCm;
    private java.math.BigDecimal weightKg;
    @Size(max = 50) private String healthStatus;
    @Size(max = 50) private String religion;
    @Size(max = 50) private String sourceProvince;
    @Size(max = 100) private String highSchool;
    @Size(max = 50) private String candidateNo;
}
