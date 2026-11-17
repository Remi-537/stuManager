package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学生档案实体：与 stu_student 表一一对应（手写 SQL 风格）。
 *
 * 设计要点：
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
    /** 曾用名 */
    /** 曾用名 *
    /
    /** 英文名 */
    private String formerName;
    /** 民族 */
    /** 英文名 *
    /
    /** 政治面貌 */
    private String englishName;
    /** 加入党团日期 */
    /** 民族 *
    /
    /** 户籍地址 */
    private String nationality;
    /** 血型 */
    /** 政治面貌 *
    /
    /** 学生类别 */
    private String politicalStatus;
    /** 入学日期 */
    /** 加入党团日期 *
    /
    /** 学历层次 */
    private java.time.LocalDate politicalJoinDate;
    /** 学制 */
    /** 户籍地址 *
    /
    /** 入学方式 */
    private String householdAddress;
    /** 联系地址 */
    /** 血型 *
    /
    /** 家庭电话 */
    private String bloodType;
    /** 邮政编码 */
    /** 学生类别 *
    /
    /** QQ号码 */
    private String studentCategory;
    /** 婚姻状况 */
    /** 入学日期 *
    /
    /** 身高，单位厘米 */
    private java.time.LocalDate enrollmentDate;
    /** 体重，单位千克 */
    /** 学历层次 *
    /
    /** 健康状况 */
    private String educationLevel;
    /** 宗教信仰 */
    /** 学制 *
    /
    /** 生源省份 */
    private String studyLength;
    /** 毕业中学 */
    /** 入学方式 *
    /
    /** 考生号 */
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

    /** 录取通知书编号 */
    private String admissionNoticeNo;
    /** 外语语种 */
    private String foreignLanguage;
    /** 考生特长 */
    private String specialty;
    /** 志愿号 */
    private Integer volunteerNo;
    /** 投档成绩 */
    private java.math.BigDecimal admissionScore;
    /** 考生类型 */
    private String candidateType;
    /** 报考科类 */
    private String examCategory;
    /** 考生类别 */
    private String candidateCategory;
    /** 毕业类别 */
    private String graduationCategory;
    /** 毕业中学代码 */
    private String highSchoolCode;
    /** 民族1 */
    private String nationality1;
    /** 证件类别 */
    private String idType;
    /** 联系手机2 */
    private String phone2;
    /** 收件人 */
    private String recipient;
    /** 考生奖励和处分 */
    private String rewardsPunishments;
    /** 总分 */
    private java.math.BigDecimal totalScore;
    /** 信息技术 */
    private java.math.BigDecimal informationTechnologyScore;
    /** 照顾分 */
    private java.math.BigDecimal bonusScore;
    /** 文化总分 */
    private java.math.BigDecimal cultureTotalScore;
    /** 文化投档分 */
    private java.math.BigDecimal cultureAdmissionScore;
    /** 专业基准分 */
    private java.math.BigDecimal majorBaseScore;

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

    /** 归档状态：0未归档 1已归档 */
    private Integer archived;

    /** 归档时间 */
    private LocalDateTime archiveTime;

    /** 归档操作人 ID */
    private Long archiveBy;

    /** 归档原因 */
    private String archiveReason;

    /** 归档批次号 */
    private String archiveBatchNo;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 学校学号ID（外部标识，不作系统主键） */
    private String schoolStudentId;

    /** 考生来源 */
    private String candidateSource;

    /** 考试类型 */
    private String examType;

}
