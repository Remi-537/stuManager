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
    /** 姓名 */
    private String name;
    @Min(value = 0, message = "性别只能为 0/1/2")
    @Max(value = 2, message = "性别只能为 0/1/2")
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期 */
    private LocalDate birthDate;
    @Size(max = 18, message = "身份证号最长 18 位")
    /** 身份证号，响应时脱敏 */
    private String idCard;
    @Size(max = 20, message = "联系电话最长 20 个字符")
    /** 联系电话，响应时脱敏 */
    private String phone;
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱最长 100 个字符")
    /** 电子邮箱 */
    private String email;
    @Size(max = 100, message = "籍贯最长 100 个字符")
    /** 籍贯 */
    private String nativePlace;
    /** 加入党团日期 */
    /** 民族 */
    @Size(max = 50) private String formerName;
    @Size(max = 100) private String englishName;
    @Size(max = 30)
    private String nationality;
    @Size(max = 50) private String politicalStatus;
    /** 加入党团日期 */
    private LocalDate politicalJoinDate;
    /** 入学日期 */
    @Size(max = 200) private String householdAddress;
    @Size(max = 10) private String bloodType;
    @Size(max = 50) private String studentCategory;
    private LocalDate enrollmentDate;
    /** QQ号码 */
    /** 入学方式 */
    @Size(max = 30) private String educationLevel;
    @Size(max = 20) private String studyLength;
    @Size(max = 50)
    private String enrollmentType;
    /** 家庭电话 */
    @Size(max = 200) private String contactAddress;
    @Size(max = 20)
    private String homePhone;
    @Size(max = 10) private String postalCode;
    @Size(max = 20)
    /** QQ号码 */
    private String qq;
    /** 身高，单位厘米 */
    @Size(max = 20) private String maritalStatus;
    private java.math.BigDecimal heightCm;
    /** 体重，单位千克 */
    private java.math.BigDecimal weightKg;
    /** 生源省份 */
    @Size(max = 50) private String healthStatus;
    @Size(max = 50) private String religion;
    @Size(max = 50)
    private String sourceProvince;
    /** 考生号 */
    @Size(max = 100) private String highSchool;
    @Size(max = 50)
    private String candidateNo;
}
