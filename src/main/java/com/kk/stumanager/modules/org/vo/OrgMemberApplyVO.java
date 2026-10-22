package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入社/任职申请行（我的申请 / 待我审批）
 */
@Data
public class OrgMemberApplyVO {

    /** 申请 ID */
    /** 记录ID */
    private Long id;

    /** 申请类型：1入社 2任职 */
    /** 业务字段：applyType */
    private Integer applyType;

    /** 申请类型文案（入社/任职） */
    /** 业务字段：applyTypeText */
    private String applyTypeText;

    /** 目标组织 ID */
    /** 业务字段：unitId */
    private Long unitId;

    /** 目标组织名称 */
    /** 业务字段：unitName */
    private String unitName;

    /** 目标组织类型：1社团 2学生会 */
    /** 业务字段：unitType */
    private Integer unitType;

    /** 目标组织类型文案（社团/学生会） */
    /** 业务字段：unitTypeText */
    private String unitTypeText;

    /** 申请人学生档案 ID */
    /** 学生档案ID */
    private Long studentId;

    /** 申请人姓名 */
    /** 学生姓名 */
    private String studentName;

    /** 任职申请的目标身份：1正职 2副职 3团委副书记（入社为空） */
    /** 业务字段：targetRole */
    private Integer targetRole;

    /** 目标身份文案（负责人/副职/团委副书记） */
    /** 业务字段：targetRoleText */
    private String targetRoleText;

    /** 申请理由 */
    /** 失败原因 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（待审批/已通过/已驳回） */
    /** 状态文案 */
    private String statusText;

    /** 审批人 ID */
    /** 业务字段：reviewerId */
    private Long reviewerId;

    /** 审批人姓名 */
    /** 业务字段：reviewerName */
    private String reviewerName;

    /** 审批意见（驳回时必有） */
    /** 业务字段：reviewOpinion */
    private String reviewOpinion;

    /** 审批时间 */
    /** 审核时间 */
    private LocalDateTime reviewTime;

    /** 申请时间 */
    /** 业务字段：applyTime */
    private LocalDateTime applyTime;
}
