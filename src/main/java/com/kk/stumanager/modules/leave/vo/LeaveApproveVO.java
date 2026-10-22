package com.kk.stumanager.modules.leave.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请假审批记录响应模型（第 44 课）
 *
 * 对应接口：GET /leave/apply/{id}/approves。
 *
 * 审批人姓名为联表（sys_user）带出的字段，直接由查询返回；
 * approveLevelText/resultText 为后端翻译好的文案（编码入库、文案出库），供前端"审批记录时间线"渲染。
 */
@Data
public class LeaveApproveVO {

    /** 审批记录ID（主键） */
    /** 记录ID */
    private Long id;

    /** 请假申请ID */
    /** 业务字段：applyId */
    private Long applyId;

    /** 审批级别码（1辅导员 2书记） */
    /** 业务字段：approveLevel */
    private Integer approveLevel;

    /** 审批级别文案（辅导员/书记；未知码时为 null） */
    /** 业务字段：approveLevelText */
    private String approveLevelText;

    /** 审批人ID */
    /** 业务字段：approverId */
    private Long approverId;

    /** 审批人姓名（联表带出，未关联时为 null） */
    /** 业务字段：approverName */
    private String approverName;

    /** 审批结果码（1同意 0驳回） */
    /** 业务字段：result */
    private Integer result;

    /** 审批结果文案（同意/驳回；未知码时为 null） */
    /** 业务字段：resultText */
    private String resultText;

    /** 审批意见（可空，≤500 字符） */
    /** 业务字段：opinion */
    private String opinion;

    /** 审批时间（ISO-8601） */
    /** 业务字段：approveTime */
    private LocalDateTime approveTime;
}
