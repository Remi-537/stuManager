package com.kk.stumanager.modules.enlist.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 征兵信息维护入参（教师端花名册 / 学费资助编辑）。
 *
 * 与导入不同：编辑弹窗是「全量提交」，字段传 null 即清空该字段；
 * 学生申请时只填军种/电话/备注，其余字段由教师后续维护。
 */
@Data
public class EnlistEditDTO {

    /** 入伍来源：1地方入伍 2学校入伍 */
    @NotNull(message = "入伍来源不能为空")
    @Min(value = 1, message = "入伍来源只能是 1地方入伍 2学校入伍")
    @Max(value = 2, message = "入伍来源只能是 1地方入伍 2学校入伍")
    private Integer source;

    /** 军种：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    @NotNull(message = "军种不能为空")
    @Min(value = 1, message = "军种只能是 1~6")
    @Max(value = 6, message = "军种只能是 1~6")
    private Integer branch;

    /** 批次 */
    @Size(max = 50, message = "批次最长 50 个字符")
    private String batch;

    /** 籍贯（县级市） */
    @Size(max = 100, message = "籍贯最长 100 个字符")
    private String nativePlace;

    /** 本人电话 */
    @Size(max = 20, message = "本人电话最长 20 个字符")
    private String contactPhone;

    /** 父亲电话 */
    @Size(max = 20, message = "父亲电话最长 20 个字符")
    private String fatherPhone;

    /** 父亲姓名 */
    @Size(max = 50, message = "父亲姓名最长 50 个字符")
    private String fatherName;

    /** 父亲身份证号 */
    @Size(max = 18, message = "父亲身份证号最长 18 个字符")
    private String fatherIdCard;

    /** 母亲号码 */
    @Size(max = 20, message = "母亲号码最长 20 个字符")
    private String motherPhone;

    /** 母亲姓名 */
    @Size(max = 50, message = "母亲姓名最长 50 个字符")
    private String motherName;

    /** 母亲身份证号 */
    @Size(max = 18, message = "母亲身份证号最长 18 个字符")
    private String motherIdCard;

    /** 家庭优待金领取人称谓 */
    @Size(max = 20, message = "优待金领取人称谓最长 20 个字符")
    private String preferentialTitle;

    /** 家庭优待金领取人姓名 */
    @Size(max = 50, message = "优待金领取人姓名最长 50 个字符")
    private String preferentialName;

    /** 家庭详细地址 */
    @Size(max = 200, message = "家庭详细地址最长 200 个字符")
    private String homeAddress;

    /** 入学时间 */
    private LocalDate enrollDate;

    /** 拟毕业时间 */
    private LocalDate expectedGraduateDate;

    /** 学历层次 */
    @Size(max = 30, message = "学历层次最长 30 个字符")
    private String educationLevel;

    /** 是否休学：0否 1是 */
    @Min(value = 0, message = "是否休学只能是 0否 1是")
    @Max(value = 1, message = "是否休学只能是 0否 1是")
    private Integer suspended;

    /** 应征地（县级市） */
    @Size(max = 100, message = "应征地最长 100 个字符")
    private String enlistPlace;

    /** 入伍通知书编号 */
    @Size(max = 50, message = "通知书编号最长 50 个字符")
    private String noticeNo;

    /** 材料收缴情况 */
    @Size(max = 200, message = "材料收缴情况最长 200 个字符")
    private String materialStatus;

    /** 学制（2/3/4 等） */
    @Size(max = 10, message = "学制最长 10 个字符")
    private String schoolingYears;

    /** 入伍时间 */
    private LocalDate enlistTime;

    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;

    /** 退役时间 */
    private LocalDate retireTime;

    /** 复学时间 */
    private LocalDate resumeTime;

    /** 毕业时间 */
    private LocalDate graduateTime;

    /** 复学就读年限 */
    @Size(max = 10, message = "复学就读年限最长 10 个字符")
    private String resumeYears;

    /** 复学就读学历层次 */
    @Size(max = 30, message = "复学就读学历层次最长 30 个字符")
    private String resumeEducationLevel;

    /** 在校就读时间（助学金：1个月/2个月等） */
    @Size(max = 50, message = "在校就读时间最长 50 个字符")
    private String studyDuration;

    /** 退役身份：士兵/士官/军官 */
    @Size(max = 20, message = "退役身份最长 20 个字符")
    private String retireIdentity;

    /** 参加何种考试考入本校 */
    @Size(max = 50, message = "参加何种考试最长 50 个字符")
    private String entranceExam;

    /** 退役证书编号 */
    @Size(max = 50, message = "退役证书编号最长 50 个字符")
    private String retireCertNo;

    /** 退役复学应缴学费 */
    @DecimalMin(value = "0", message = "退役复学应缴学费不能为负数")
    @Digits(integer = 10, fraction = 2, message = "退役复学应缴学费最多 10 位整数、2 位小数")
    private BigDecimal retireTuitionDue;

    /** 学费资助金额 */
    @DecimalMin(value = "0", message = "学费资助金额不能为负数")
    @Digits(integer = 10, fraction = 2, message = "学费资助金额最多 10 位整数、2 位小数")
    private BigDecimal tuitionAidAmount;

    /** 减免明细 */
    @Size(max = 500, message = "减免明细最长 500 个字符")
    private String tuitionReduceDetail;

    /** 学费减免表格是否寄送：0否 1是 */
    @Min(value = 0, message = "学费减免表格是否寄送只能是 0否 1是")
    @Max(value = 1, message = "学费减免表格是否寄送只能是 0否 1是")
    private Integer tuitionReduceFormSent;

    /** 助学金是否发放：0否 1是 */
    @Min(value = 0, message = "助学金是否发放只能是 0否 1是")
    @Max(value = 1, message = "助学金是否发放只能是 0否 1是")
    private Integer grantPaid;

    /** 助学金金额 */
    @DecimalMin(value = "0", message = "助学金金额不能为负数")
    @Digits(integer = 10, fraction = 2, message = "助学金金额最多 10 位整数、2 位小数")
    private BigDecimal grantAmount;

    /** 助学金档次：一档/二档/三档 */
    @Size(max = 20, message = "助学金档次最长 20 个字符")
    private String grantLevel;

    /** 助学金学年（如 2025-2026） */
    @Size(max = 20, message = "助学金学年最长 20 个字符")
    private String grantYear;

    /** 助学金学期：秋季学期/春季学期 */
    @Size(max = 20, message = "助学金学期最长 20 个字符")
    private String grantTerm;

    /** 学费是否补偿：0否 1是 */
    @Min(value = 0, message = "学费是否补偿只能是 0否 1是")
    @Max(value = 1, message = "学费是否补偿只能是 0否 1是")
    private Integer tuitionCompensated;

    /** 学费补偿金额 */
    @DecimalMin(value = "0", message = "学费补偿金额不能为负数")
    @Digits(integer = 10, fraction = 2, message = "学费补偿金额最多 10 位整数、2 位小数")
    private BigDecimal compensationAmount;

    /** 补偿明细 */
    @Size(max = 500, message = "补偿明细最长 500 个字符")
    private String compensationDetail;

    /** 与学生关系（持卡人） */
    @Size(max = 50, message = "与学生关系最长 50 个字符")
    private String relationship;

    /** 持卡人手机号 */
    @Size(max = 20, message = "持卡人手机号最长 20 个字符")
    private String cardHolderPhone;

    /** 联系人手机号 */
    @Size(max = 20, message = "联系人手机号最长 20 个字符")
    private String contactPersonPhone;

    /** 持卡人姓名 */
    @Size(max = 50, message = "持卡人姓名最长 50 个字符")
    private String cardHolder;

    /** 银行卡号 */
    @Size(max = 50, message = "银行卡号最长 50 个字符")
    private String bankCardNo;

    /** 开户行（支行） */
    @Size(max = 200, message = "开户行最长 200 个字符")
    private String bankBranch;
}
