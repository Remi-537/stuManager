package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机处置记录响应模型
 *
 * 处置时间线的一项，用于 GET /crisis/incident/{id}/actions 与详情接口的 actions 元素。
 *
 * executorName 联表带出，前端时间轴可直接显示「谁在什么时候做了什么」。
 * 处置记录是审计证据：只有新增与查询，不修改、不删除。
 */
@Data
public class CrisisActionVO {

    /** 处置记录主键 */
    /** 记录ID */
    private Long id;

    /** 事件ID */
    /** 业务字段：incidentId */
    private Long incidentId;

    /** 处置时间，格式 yyyy-MM-dd HH:mm:ss；列表按此字段升序 */
    /** 业务字段：actionTime */
    private LocalDateTime actionTime;

    /** 处置措施，最长 1000 个字符 */
    /** 业务字段：measure */
    private String measure;

    /** 执行人用户ID（取登录人，不信前端传值） */
    /** 业务字段：executorId */
    private Long executorId;

    /** 执行人姓名；联表带出，未关联时为 null */
    /** 业务字段：executorName */
    private String executorName;

    /** 处置效果，最长 500 个字符；可空 */
    /** 业务字段：effect */
    private String effect;

    /** 创建时间（记录落库时间），格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
