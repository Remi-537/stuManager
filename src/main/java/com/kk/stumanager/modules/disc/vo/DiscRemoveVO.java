package com.kk.stumanager.modules.disc.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 解除处分申请响应模型
 *
 * 对应接口：GET /disc/remove/page。
 *
 * 学生姓名/班级名/决定文号为联表带出的字段，直接由查询返回；statusText 为后端翻译好的文案。
 */
@Data
public class DiscRemoveVO {

    /** 解除申请ID（主键） */
    /** 记录ID */
    private Long id;

    /** 处分决定ID */
    /** 业务字段：decisionId */
    private Long decisionId;

    /** 处分决定文号（联表带出，未关联时为 null） */
    /** 业务字段：decisionNo */
    private String decisionNo;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null） */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null） */
    /** 班级名称 */
    private String className;

    /** 表现总结/解除理由（≤1000 字符） */
    /** 失败原因 */
    private String reason;

    /** 解除处分状态（0待审批 1已批准 2已驳回） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 解除申请状态文案（如 待审批） */
    /** 状态文案 */
    private String statusText;

    /** 审批人ID（未审批时为 null） */
    /** 业务字段：approveBy */
    private Long approveBy;

    /** 审批时间（未审批时为 null，ISO-8601） */
    /** 业务字段：approveTime */
    private LocalDateTime approveTime;

    /** 审批意见（未审批时为 null，≤500 字符） */
    /** 备注 */
    private String remark;

    /** 创建时间（ISO-8601） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
