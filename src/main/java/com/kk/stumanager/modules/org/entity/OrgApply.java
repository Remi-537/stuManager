package com.kk.stumanager.modules.org.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 组织成立/解散申请实体（含审批结果）。
 *
 * 对应表：org_apply。单级审批（部长申请 → 院团委一次拍板），审批结果直接放主表——
 * 分表的收益是"多级流水"（对照 leave_apply+leave_approve），没有多级就不要分表。
 * 审批通过的组织行才落 org_unit，主表里永远只有"已成立"的组织。
 */
@Data
public class OrgApply {

    /** 主键 */
    private Long id;

    /** 申请类型：1成立 2解散 */
    private Integer applyType;

    /** 解散时必填：要解散的组织 ID */
    private Long targetUnitId;

    /** 申请人学生档案 ID（stu_student.id） */
    private Long applicantStudentId;

    /** 成立时必填：1社团 2学生会 */
    private Integer unitType;

    /** 成立时的组织名称 */
    private String unitName;

    /** 成立"部门"时指向所属学生会 ID */
    private Long parentId;

    /** 归属学院 ID（由申请人档案推导，服务端落库） */
    private Long collegeId;

    /** 指导老师 */
    private String advisor;

    /** 申请理由 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 3撤回 */
    private Integer status;

    /** 审批人（sys_user.id，教师=团委书记口径） */
    private Long reviewerId;

    /** 审批意见（驳回时必填） */
    private String reviewOpinion;

    /** 审批时间 */
    private LocalDateTime reviewTime;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
