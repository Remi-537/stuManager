package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动 PU 发放名单行（第 60 课）。
 *
 * 一行 = 一个"已签到/已签退"的报名记录，附带角色档位、分值、发放状态与**可发放判定**。
 * 判定放在后端的原因：前端算不出"未签退不算数""已到账不能重复发"这类规则，
 * 而发放是不可逆动作，宁可让后端多回一个 `eligible` + `reason`，也不让前端凭状态猜。
 */
@Data
public class PuPendingVO {

    /** 报名记录 ID（发放接口按它多选：signupIds[]） */
    /** 业务字段：signupId */
    private Long signupId;

    /** 学生档案 ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学号（sys_user.user_no，联表带出） */
    /** 学号 */
    private String studentNo;

    /** 姓名 */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称 */
    /** 班级名称 */
    private String className;

    /** 报名所选档位 ID */
    /** 业务字段：puRoleId */
    private Long puRoleId;

    /** 报名所选档位名称（如"参赛者"；未选档位为 null） */
    /** 业务字段：roleName */
    private String roleName;

    /** PU 分值（发放流水里定格的值） */
    /** 业务字段：puScore */
    private BigDecimal puScore;

    /** 报名状态：3已签到 4已签退 */
    /** 业务字段：signupStatus */
    private Integer signupStatus;

    /** 报名状态文案 */
    /** 业务字段：signupStatusText */
    private String signupStatusText;

    /** 签到时间 */
    /** 业务字段：checkinTime */
    private LocalDateTime checkinTime;
    /** 签到方式：1扫码 2教师补签（未签到为 null） */
    /** 业务字段：checkinType */
    private Integer checkinType;
    /** 签到方式文案（扫码/教师补签） */
    /** 业务字段：checkinTypeText */
    private String checkinTypeText;

    /** 签退时间 */
    /** 业务字段：checkoutTime */
    private LocalDateTime checkoutTime;
    /** 签退方式：1扫码 2教师补签（未签退为 null） */
    /** 业务字段：checkoutType */
    private Integer checkoutType;
    /** 签退方式文案（扫码/教师补签） */
    /** 业务字段：checkoutTypeText */
    private String checkoutTypeText;

    /** PU 流水 ID（尚未产生流水时为 null） */
    /** 业务字段：ledgerId */
    private Long ledgerId;

    /** 发放状态：0待发放 1已到账 2已撤销（无流水为 null） */
    /** 业务字段：puStatus */
    private Integer puStatus;

    /** 发放状态文案 */
    /** 业务字段：puStatusText */
    private String puStatusText;

    /** 发放时间 */
    /** 业务字段：issueTime */
    private LocalDateTime issueTime;

    /** 发放人姓名 */
    /** 业务字段：issueByName */
    private String issueByName;

    /** 是否可发放（后端判定：有 status=0 的流水） */
    /** 业务字段：eligible */
    private Boolean eligible;

    /** 不可发放原因（eligible=true 时为 null） */
    /** 失败原因 */
    private String reason;
}
