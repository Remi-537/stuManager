package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import lombok.Data;

import java.time.LocalDate;
import java.math.BigDecimal;

/**
 * 学生建档/编辑入参
 *
 * 新增（POST /student）与编辑（PUT /student/{id}）共用；编辑时 studentNo 不可改——它是业务引用键。
 *
 * 建档的连锁反应：学号 = 登录账号 username + 统一初始密码 123456 + 学生角色，由 Service 跨模块完成（事务双写）。
 */
@Data
public class StuStudentCreate {

    /** 可选：新建时若留空则使用统一初始密码 123456（首次登录强制改密）；编辑时用于管理员重置密码。 */
    @Size(min = 6, max = 100, message = "密码长度需在 6~100 位之间")
    private String password;

    /** 学号：必填，3~50 个字符，全局唯一；同时作为登录账号（编辑时不可修改） */
    @NotBlank(message = "学号不能为空")
    @Size(min = 3, max = 50, message = "学号长度需在 3~50 之间")
    private String studentNo;

    /** 姓名：必填，最长 50 个字符 */
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String name;

    /** 性别：可空，默认 0；取值范围 0未知 / 1男 / 2女 */
    @Min(value = 0, message = "性别只能为 0/1/2")
    @Max(value = 2, message = "性别只能为 0/1/2")
    private Integer gender;

    /** 出生日期：可空；格式 yyyy-MM-dd，如 2006-01-01 */
    private LocalDate birthDate;

    /** 身份证号：可空，最长 18 位；查询/列表返回时自动脱敏 */
    @Size(max = 18, message = "身份证号最长 18 位")
    private String idCard;

    /** 联系电话：可空，最长 20 个字符 */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 籍贯：可空，最长 100 个字符，如 山东济南 */
    @Size(max = 100, message = "籍贯最长 100 个字符")
    private String nativePlace;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱最长100个字符")
    /** 电子邮箱 */
    private String email;

    /** 曾用名 */
    @Size(max = 50) private String formerName;
    /** 英文名 */
    @Size(max = 100) private String englishName;
    /** 民族 */
    @Size(max = 30) private String nationality;
    /** 政治面貌 */
    @Size(max = 50) private String politicalStatus;
    /** 加入党团日期 */
    private LocalDate politicalJoinDate;
    /** 户籍地址 */
    @Size(max = 200) private String householdAddress;
    /** 血型 */
    @Size(max = 10) private String bloodType;
    /** 学生类别 */
    @Size(max = 50) private String studentCategory;
    /** 入学日期 */
    private LocalDate enrollmentDate;
    /** 学历层次 */
    @Size(max = 30) private String educationLevel;
    /** 学制 */
    @Size(max = 20) private String studyLength;
    /** 入学方式 */
    @Size(max = 50) private String enrollmentType;
    /** 通讯地址 */
    @Size(max = 200) private String contactAddress;
    /** 家庭电话 */
    @Size(max = 20) private String homePhone;
    /** 邮政编码 */
    @Size(max = 10) private String postalCode;
    /** QQ号码 */
    @Size(max = 20) private String qq;
    /** 婚姻状况 */
    @Size(max = 20) private String maritalStatus;
    /** 身高，单位厘米 */
    private BigDecimal heightCm;
    /** 体重，单位千克 */
    private BigDecimal weightKg;
    /** 健康状况 */
    @Size(max = 50) private String healthStatus;
    /** 宗教信仰 */
    @Size(max = 50) private String religion;
    /** 生源省份 */
    @Size(max = 50) private String sourceProvince;
    /** 毕业中学 */
    @Size(max = 100) private String highSchool;
    /** 考生号 */
    @Size(max = 50) private String candidateNo;

    /** 录取通知书编号 */
    @Size(max = 50) private String admissionNoticeNo;
    /** 外语语种 */
    @Size(max = 50) private String foreignLanguage;
    /** 考生特长 */
    @Size(max = 500) private String specialty;
    /** 志愿号 */
    private Integer volunteerNo;
    /** 投档成绩 */
    private BigDecimal admissionScore;
    /** 考生类型 */
    @Size(max = 50) private String candidateType;
    /** 报考科类 */
    @Size(max = 100) private String examCategory;
    /** 考生类别 */
    @Size(max = 50) private String candidateCategory;
    /** 毕业类别 */
    @Size(max = 50) private String graduationCategory;
    /** 毕业中学代码 */
    @Size(max = 50) private String highSchoolCode;
    /** 民族1 */
    @Size(max = 30) private String nationality1;
    /** 证件类别 */
    @Size(max = 50) private String idType;
    /** 联系手机2 */
    @Size(max = 20) private String phone2;
    /** 收件人 */
    @Size(max = 50) private String recipient;
    /** 考生奖励和处分 */
    @Size(max = 1000) private String rewardsPunishments;
    /** 总分 */
    private BigDecimal totalScore;
    /** 信息技术 */
    private BigDecimal informationTechnologyScore;
    /** 照顾分 */
    private BigDecimal bonusScore;
    /** 文化总分 */
    private BigDecimal cultureTotalScore;
    /** 文化投档分 */
    private BigDecimal cultureAdmissionScore;
    /** 专业基准分 */
    private BigDecimal majorBaseScore;

    /** 所在班级 ID：可空（空=未分班）；与 classCode 二选一，本字段优先 */
    private Long classId;

    /** 所在班级编码：可空，最长 20 位；与 classId 二选一，classId 优先 */
    @Size(max = 20, message = "班级编码最长 20 位")
    private String classCode;

    /** 入学年份：可空，最长 10 个字符，如 2024 */
    @Size(max = 10, message = "入学年份最长 10 个字符")
    private String enrollYear;

    /** 学籍状态：可空，默认 0；取值范围 0在读 / 1休学 / 2退学 / 3毕业 / 4入伍保留学籍 */
    @Min(value = 0, message = "学籍状态只能为 0~4")
    @Max(value = 4, message = "学籍状态只能为 0~4")
    private Integer status;

    /** 宿舍楼：可空，最长 50 个字符，如 1号楼 */
    @Size(max = 50, message = "宿舍楼最长 50 个字符")
    private String dormBuilding;

    /** 宿舍号：可空，最长 50 个字符，如 302 */
    @Size(max = 50, message = "宿舍号最长 50 个字符")
    private String dormRoom;

    /** 学校学号ID（外部标识，不作系统主键） */
    @Size(max = 100, message = "学校学号ID（外部标识，不作系统主键）不能超过100个字符")
    private String schoolStudentId;

    /** 考生来源 */
    @Size(max = 100, message = "考生来源不能超过100个字符")
    private String candidateSource;

    /** 考试类型 */
    @Size(max = 100, message = "考试类型不能超过100个字符")
    private String examType;

}
