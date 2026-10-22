package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织申请行（我的申请 / 待我审批）
 */
@Data
public class OrgApplyVO {

    /** 申请 ID */
    /** 记录ID */
    private Long id;

    /** 申请类型：1成立 2解散 */
    /** 业务字段：applyType */
    private Integer applyType;

    /** 申请类型文案（成立/解散） */
    /** 业务字段：applyTypeText */
    private String applyTypeText;

    /** 解散目标组织 ID（解散时必有） */
    /** 业务字段：targetUnitId */
    private Long targetUnitId;

    /** 解散目标组织名称 */
    /** 业务字段：targetUnitName */
    private String targetUnitName;

    /** 申请人学生档案 ID */
    /** 业务字段：applicantStudentId */
    private Long applicantStudentId;

    /** 申请人姓名 */
    /** 业务字段：applicantName */
    private String applicantName;

    /** 成立时必填：1社团 2学生会 */
    /** 业务字段：unitType */
    private Integer unitType;

    /** 组织类型文案（社团/学生会） */
    /** 业务字段：unitTypeText */
    private String unitTypeText;

    /** 成立时的组织名称 */
    /** 业务字段：unitName */
    private String unitName;

    /** 所属学生会 ID（成立部门时必有） */
    /** 业务字段：parentId */
    private Long parentId;

    /** 归属学院 ID */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 归属学院名称 */
    /** 学院名称 */
    private String collegeName;

    /** 指导老师 */
    /** 业务字段：advisor */
    private String advisor;

    /** 申请理由 */
    /** 失败原因 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 3撤回 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（待审批/已通过/已驳回/已撤回） */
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
