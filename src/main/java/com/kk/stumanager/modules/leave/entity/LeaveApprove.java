package com.kk.stumanager.modules.leave.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假审批记录实体：与 leave_approve 表一一对应（第 12 课启用）。
 *
 * 审批留痕铁律（第 11 课建表时的设计，本课兑现）：
 * 一条记录 = 一次审批动作，只 insert 不 update 不 delete——
 * 辅导员/书记两级审批就是同一张表两行记录，approveLevel 区分级别。
 */
@Data
public class LeaveApprove {

    /** 主键 */
    private Long id;

    /** 请假申请ID（→leave_apply.id） */
    private Long applyId;

    /** 审批级别：1辅导员 2书记 */
    private Integer approveLevel;

    /** 审批人ID（→sys_user.id） */
    private Long approverId;

    /** 审批结果：1同意 0驳回 */
    private Integer result;

    /** 审批意见 */
    private String opinion;

    /** 审批时间 */
    private LocalDateTime approveTime;
}
