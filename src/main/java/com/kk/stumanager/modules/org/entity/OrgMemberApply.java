package com.kk.stumanager.modules.org.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入社/任职申请实体（含审批结果）。
 *
 * 对应表：org_member_apply。普通学生报名入组织（可选部门）与在册成员申请任职共用一张表，
 * apply_type 区分；审批通过副作用不同（入社=插成员行 rank=5，任职=改成员 rank）。
 */
@Data
public class OrgMemberApply {

    /** 主键 */
    private Long id;

    /** 申请类型：1入社 2任职 */
    private Integer applyType;

    /** 目标组织 ID（org_unit.id） */
    private Long unitId;

    /** 申请人学生档案 ID（stu_student.id） */
    private Long studentId;

    /** 任职申请必填：1正职 2副职 3团委副书记 */
    private Integer targetRole;

    /** 申请理由 */
    private String reason;

    /** 状态：0待审批 1通过 2驳回 */
    private Integer status;

    /** 审批人（sys_user.id） */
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
