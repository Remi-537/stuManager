package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织申请行（我的申请 / 待我审批）
 */
@Data
public class OrgApplyVO {

    /** 申请 ID */
    private Long id;

    /** 申请类型：1成立 2解散 */
    private Integer applyType;

    /** 申请类型文案（成立/解散） */
    private String applyTypeText;

    /** 解散目标组织 ID（解散时必有） */
    private Long targetUnitId;

    /** 解散目标组织名称 */
    private String targetUnitName;

    /** 申请人学生档案 ID */
    private Long applicantStudentId;

    /** 申请人姓名 */
    private String applicantName;

    /** 成立时必填：1社团 2学生会 */
    private Integer unitType;

    /** 组织类型文案（社团/学生会） */
    private String unitTypeText;

    /** 成立时的组织名称 */
    private String unitName;

    /** 所属学生会 ID（成立部门时必有） */
    private Long parentId;

    /** 归属学院 ID */
    private Long collegeId;

    /** 归属学院名称 */
    private String collegeName;

    /** 指导老师 */
    private String advisor;

    /** 申请理由 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 3撤回 */
    private Integer status;

    /** 状态文案（待审批/已通过/已驳回/已撤回） */
    private String statusText;

    /** 审批人 ID */
    private Long reviewerId;

    /** 审批人姓名 */
    private String reviewerName;

    /** 审批意见（驳回时必有） */
    private String reviewOpinion;

    /** 审批时间 */
    private LocalDateTime reviewTime;

    /** 申请时间 */
    private LocalDateTime applyTime;
}
