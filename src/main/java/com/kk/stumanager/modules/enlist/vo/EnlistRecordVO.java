package com.kk.stumanager.modules.enlist.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 应征登记响应模型
 *
 * 列表（GET /enlist/page、GET /enlist/my/page）与详情（GET /enlist/{id}）共用。
 *
 * 联表字段 studentName / studentNo / className / collegeName / majorName 等由 SQL 带出；
 * 状态、军种、来源、是否等文案由 Service 翻译；详情额外返回 attachments。
 * 数据范围：院长/书记本院、辅导员本班；学生仅本人记录。
 */
@Data
public class EnlistRecordVO {

    /** 记录ID */
    private Long id;

    /** 学生档案ID */
    private Long studentId;

    // ===== 学生档案（联表带出，只读） =====

    /** 学生姓名 */
    private String studentName;

    /** 学号（优先 sys_user.user_no，空则回退 username） */
    private String studentNo;

    /** 性别：0未知 1男 2女 */
    private Integer gender;

    /** 性别文案：男/女/未知 */
    private String genderText;

    /** 身份证号（原始值，导出时统一转大写） */
    private String idCard;

    /** 学生档案电话（本人电话未填时回退展示） */
    private String studentPhone;

    /** 学生档案籍贯（记录未填时回退展示） */
    private String studentNativePlace;

    /** 学生档案家庭住址（记录未填时回退展示） */
    private String studentHouseholdAddress;

    /** 学生档案入学时间（记录未填时回退展示） */
    private LocalDate studentEnrollmentDate;

    /** 学生档案学历层次（记录未填时回退展示） */
    private String studentEducationLevel;

    /** 学生档案学制（记录未填时回退展示） */
    private String studentStudyLength;

    // ===== 组织信息（联表带出） =====

    /** 班级名称 */
    private String className;

    /** 学院名称 */
    private String collegeName;

    /** 专业名称 */
    private String majorName;

    // ===== 业务字段 =====

    /** 应征年份（yyyy） */
    private String applyYear;

    /** 军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    private Integer branch;

    /** 军种文案 */
    private String branchText;

    /** 入伍来源：1地方入伍 2学校入伍 */
    private Integer source;

    /** 入伍来源文案 */
    private String sourceText;

    /** 批次 */
    private String batch;

    /** 籍贯（县级市） */
    private String nativePlace;

    /** 本人电话 */
    private String contactPhone;

    /** 父亲电话 */
    private String fatherPhone;

    /** 父亲姓名 */
    private String fatherName;

    /** 父亲身份证号 */
    private String fatherIdCard;

    /** 母亲号码 */
    private String motherPhone;

    /** 母亲姓名 */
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

    /** 是否休学文案：是/否（未填为 null） */
    private String suspendedText;

    /** 应征地（县级市） */
    private String enlistPlace;

    /** 入伍通知书编号 */
    private String noticeNo;

    /** 材料收缴情况 */
    private String materialStatus;

    /** 学制（2/3/4 等） */
    private String schoolingYears;

    /** 备注 */
    private String remark;

    /** 状态：0已登记 1初审通过 2终审通过 3已入伍 9已驳回 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    // ===== 审核信息 =====

    /** 初审人姓名 */
    private String confirmByName;

    /** 初审时间 */
    private LocalDateTime confirmTime;

    /** 初审意见 */
    private String confirmOpinion;

    /** 终审人姓名 */
    private String auditByName;

    /** 终审时间 */
    private LocalDateTime auditTime;

    /** 终审意见 */
    private String auditOpinion;

    /** 驳回原因 */
    private String rejectReason;

    // ===== 入伍 / 复学 =====

    /** 入伍时间 */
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

    /** 参加何种考试考入本校 */
    private String entranceExam;

    /** 退役证书编号 */
    private String retireCertNo;

    // ===== 学费资助 =====

    /** 退役复学应缴学费 */
    private BigDecimal retireTuitionDue;

    /** 学费资助金额 */
    private BigDecimal tuitionAidAmount;

    /** 减免明细 */
    private String tuitionReduceDetail;

    /** 学费减免表格是否寄送：0否 1是 */
    private Integer tuitionReduceFormSent;

    /** 学费减免表格是否寄送文案 */
    private String tuitionReduceFormSentText;

    /** 助学金是否发放：0否 1是 */
    private Integer grantPaid;

    /** 助学金是否发放文案 */
    private String grantPaidText;

    /** 助学金金额 */
    private BigDecimal grantAmount;

    /** 助学金档次：一档/二档/三档 */
    private String grantLevel;

    /** 助学金学年（如 2025-2026） */
    private String grantYear;

    /** 助学金学期：秋季学期/春季学期 */
    private String grantTerm;

    /** 学费是否补偿：0否 1是 */
    private Integer tuitionCompensated;

    /** 学费是否补偿文案 */
    private String tuitionCompensatedText;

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

    // ===== 时间 =====

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 材料附件（仅详情返回） */
    private List<EnlistAttachmentVO> attachments;
}
