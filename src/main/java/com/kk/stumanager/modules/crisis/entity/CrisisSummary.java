package com.kk.stumanager.modules.crisis.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置总结实体：与 crisis_summary 表一一对应。
 *
 * 【设计说明：一对一关系怎么表达】一个事件一份总结——唯一键 uk_incident(incident_id) 表达。
 * Service 层用"查到就更新、没有就插入"（upsert）实现"可反复修改的复盘文档"，
 * 与 assess_record 的 upsert 同款思路；但这里改的是整篇总结，所以直接覆盖四个字段。
 */
@Data
public class CrisisSummary {

    /** 主键 */
    private Long id;

    /** 事件ID（→crisis_incident.id，唯一） */
    private Long incidentId;

    /** 原因分析 */
    private String causeAnalysis;

    /** 处置经过与结果 */
    private String handlingProcess;

    /** 经验教训 */
    private String lesson;

    /** 改进措施 */
    private String improvement;

    /** 总结人用户ID */
    private Long summaryBy;

    /** 总结时间 */
    private LocalDateTime summaryTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
