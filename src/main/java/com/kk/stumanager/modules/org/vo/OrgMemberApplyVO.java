package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入社/任职申请行（我的申请 / 待我审批）
 */
@Data
public class OrgMemberApplyVO {

    /** 申请 ID */
    private Long id;

    /** 申请类型：1入社 2任职 */
    private Integer applyType;

    /** 申请类型文案（入社/任职） */
    private String applyTypeText;

    /** 目标组织 ID */
    private Long unitId;

    /** 目标组织名称 */
    private String unitName;

    /** 目标组织类型：1社团 2学生会 */
    private Integer unitType;

    /** 目标组织类型文案（社团/学生会） */
    private String unitTypeText;

    /** 申请人学生档案 ID */
    private Long studentId;

    /** 申请人姓名 */
    private String studentName;

    /** 任职申请的目标身份：1正职 2副职 3团委副书记（入社为空） */
    private Integer targetRole;

    /** 目标身份文案（负责人/副职/团委副书记） */
    private String targetRoleText;

    /** 申请理由 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 */
    private Integer status;

    /** 状态文案（待审批/已通过/已驳回） */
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
