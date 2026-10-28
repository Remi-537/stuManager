package com.kk.stumanager.modules.enlist.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 应征登记实体：与 enlist_record 表一一对应。
 *
 * 【设计说明：学生申请型模块】学生本人登记（一人一年一条），辅导员本班初审，
 * 书记/院长本院终审，终审通过后可标记入伍。驳回是终态——
 * 学生需重新登记产生新记录（旧记录保留作为历史，不覆盖）。
 *
 * 【三列冗余同源】student_id/class_id/college_id 与危机、重点关注同款：
 * 范围过滤只看冗余列，登记时从学生档案带出，保证一致性。
 */
@Data
public class EnlistRecord {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id，登记人本人） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 应征年份（yyyy，一人一年一条） */
    private String applyYear;

    /** 军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    private Integer branch;

    /** 入伍来源：1地方入伍 2学校入伍 */
    private Integer source;

    /** 批次（花名册） */
    private String batch;

    /** 籍贯（县级市） */
    private String nativePlace;

    /** 联系电话（可空） */
    private String contactPhone;

    /** 父亲电话 */
    private String fatherPhone;

    /** 父亲姓名（信息采集表导入） */
    private String fatherName;

    /** 父亲身份证号 */
    private String fatherIdCard;

    /** 母亲号码 */
    private String motherPhone;

    /** 母亲姓名（信息采集表导入） */
    private String motherName;

    /** 母亲身份证号 */
    private String motherIdCard;

    /** 家庭优待金领取人称谓 */
    private String preferentialTitle;

    /** 家庭优待金领取人姓名 */
    private String preferentialName;

    /** 家庭详细地址 */
    private String homeAddress;

    /** 入学时间 */
    private LocalDate enrollDate;

    /** 拟毕业时间 */
    private LocalDate expectedGraduateDate;

    /** 学历层次 */
    private String educationLevel;

    /** 是否休学：0否 1是 */
    private Integer suspended;

    /** 应征地（县级市） */
    private String enlistPlace;

    /** 入伍通知书编号 */
    private String noticeNo;

    /** 材料收缴情况 */
    private String materialStatus;

    /** 学制（2/3/4 等） */
    private String schoolingYears;

    /** 备注（可空） */
    private String remark;

    /** 状态机：0已登记 1初审通过 2终审通过 3已入伍 9已驳回 */
    private Integer status;

    /** 初审人用户ID */
    private Long confirmBy;

    /** 初审时间 */
    private LocalDateTime confirmTime;

    /** 初审意见（可空） */
    private String confirmOpinion;

    /** 终审人用户ID */
    private Long auditBy;

    /** 终审时间 */
    private LocalDateTime auditTime;

    /** 终审意见（可空） */
    private String auditOpinion;

    /** 驳回人用户ID */
    private Long rejectBy;

    /** 驳回时间 */
    private LocalDateTime rejectTime;

    /** 驳回原因（驳回时必填） */
    private String rejectReason;

    /** 入伍时间（标记入伍时写入） */
    private LocalDateTime enlistTime;

    /** 退役时间 */
    private LocalDate retireTime;

    /** 复学时间 */
    private LocalDate resumeTime;

    /** 毕业时间 */
    private LocalDate graduateTime;

    /** 复学就读年限 */
    private String resumeYears;

    /** 复学就读学历层次 */
    private String resumeEducationLevel;

    /** 在校就读时间（助学金：1个月/2个月等） */
    private String studyDuration;

    /** 退役身份：士兵/士官/军官 */
    private String retireIdentity;

    /** 参加何种考试考入本校（高考/对口升学/单招等） */
    private String entranceExam;

    /** 退役证书编号 */
    private String retireCertNo;

    /** 退役复学应缴学费 */
    private BigDecimal retireTuitionDue;

    /** 学费资助金额 */
    private BigDecimal tuitionAidAmount;

    /** 减免明细 */
    private String tuitionReduceDetail;

    /** 助学金档次：一档/二档/三档 */
    private String grantLevel;

    /** 助学金学年（如 2025-2026） */
    private String grantYear;

    /** 助学金学期：秋季学期/春季学期 */
    private String grantTerm;

    /** 学费减免表格是否寄送：0否 1是 */
    private Integer tuitionReduceFormSent;

    /** 助学金是否发放：0否 1是 */
    private Integer grantPaid;

    /** 助学金金额 */
    private BigDecimal grantAmount;

    /** 学费是否补偿：0否 1是 */
    private Integer tuitionCompensated;

    /** 学费补偿金额 */
    private BigDecimal compensationAmount;

    /** 补偿明细 */
    private String compensationDetail;

    /** 与学生关系（持卡人） */
    private String relationship;

    /** 持卡人手机号 */
    private String cardHolderPhone;

    /** 联系人手机号 */
    private String contactPersonPhone;

    /** 持卡人姓名 */
    private String cardHolder;

    /** 银行卡号 */
    private String bankCardNo;

    /** 开户行（支行） */
    private String bankBranch;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}