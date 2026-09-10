package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机处置记录响应模型
 *
 * <p>处置时间线的一项，用于 GET /crisis/incident/{id}/actions 与详情接口的 actions 元素。</p>
 *
 * <p>executorName 由 XML LEFT JOIN sys_user 带出——前端时间轴直接显示「谁在什么时候做了什么」。
 * 处置记录是审计证据：只有 insert + select，没有 update/delete 的 SQL。</p>
 *
 * <p>第 26 课知识点：时间线不是一张特殊的表，而是「同一张表按时间排序 + 前端换个组件渲染」
 * （el-timeline），后端只负责按序返回。</p>
 */
@Data
public class CrisisActionVO {

    /** 处置记录主键；数据来源：crisis_action.id；非空 */
    private Long id;

    /** 事件ID（→crisis_incident.id）；数据来源：crisis_action.incident_id；非空 */
    private Long incidentId;

    /** 处置时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_action.action_time；非空（列表按此字段升序） */
    private LocalDateTime actionTime;

    /** 处置措施；长度上限 1000 字符；数据来源：crisis_action.measure；非空 */
    private String measure;

    /** 执行人用户ID（→sys_user.id，取登录人，不信前端传值）；数据来源：crisis_action.executor_id；非空 */
    private Long executorId;

    /** 执行人姓名；数据来源：XML LEFT JOIN sys_user.real_name；执行账号缺失时为 null */
    private String executorName;

    /** 处置效果；长度上限 500 字符；数据来源：crisis_action.effect；可空 */
    private String effect;

    /** 创建时间（记录落库时间）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_action.create_time；非空 */
    private LocalDateTime createTime;
}
