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
 * 由查询一次性带出；身份证号在出参时脱敏，手机号按当前业务规则保留完整号码。
 */
@Data
public class StuStudentVO {

    /** 学生档案 ID */
    /** 记录ID */
    private Long id;
    /** 登录账号 ID，一学生一账号 */
    /** 业务字段：userId */
    private Long userId;

    /** 登录账号。联表带出，未关联时为 null */
    /** 业务字段：username */
    private String username;

    /** 学号。联表带出，未关联时为 null */
    /** 工号 */
    private String userNo;
    /** 头像访问地址。 */
    /** 业务字段：avatarUrl */
    private String avatarUrl;
    /** 电子邮箱，来自登录账号。 */
    /** 电子邮箱 */
    private String email;

    /** 姓名 */
    /** 姓名 */
    private String name;
    /** 性别：0未知 1男 2女 */
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 出生日期：格式 yyyy-MM-dd；可为 null */
    /** 出生日期 */
    private LocalDate birthDate;

    /** 身份证号。已脱敏：前4后4；可为 null */
    /** 身份证号，响应时脱敏 */
    private String idCard;

    /** 联系电话。已脱敏：前3后4；可为 null */
    /** 联系电话，响应时脱敏 */
    private String phone;
    /** 籍贯；可为 null */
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
    /** 所在班级 ID；为 null 表示未分班 */
    /** 业务字段：classId */
    private Long classId;

    /** 班级名称。联表带出，未关联时为 null */
    /** 班级名称 */
    private String className;

    /** 所属学院 ID，取自所关联班级；未分班时为 null */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 学院名称。联表带出，未关联时为 null */
    /** 学院名称 */
    private String collegeName;

    /** 所属专业 ID，取自所关联班级；未分班时为 null */
    /** 业务字段：majorId */
    private Long majorId;

    /** 专业名称。联表带出，未关联时为 null */
    /** 专业名称 */
    private String majorName;

    /** 入学年份：格式 yyyy，如 2024；可为 null */
    /** 入学年份 */
    private String enrollYear;
    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 宿舍楼；可为 null */
    /** 业务字段：dormBuilding */
    private String dormBuilding;
    /** 宿舍号；可为 null */
    /** 业务字段：dormRoom */
    private String dormRoom;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 归档状态：0未归档 1已归档 */
    private Integer archived;

    /** 归档时间：格式 yyyy-MM-dd HH:mm:ss；未归档时为 null */
    private LocalDateTime archiveTime;

    /** 归档操作人 ID；未归档时为 null */
    private Long archiveBy;

    /** 归档操作人姓名（联表带出） */
    private String archiveByName;

    /** 归档原因 */
    private String archiveReason;

    /** 归档批次号 */
    private String archiveBatchNo;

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

    /** 学校学号ID（外部标识，不作系统主键） */
    private String schoolStudentId;

    /** 考生来源 */
    private String candidateSource;

    /** 考试类型 */
    private String examType;

}
