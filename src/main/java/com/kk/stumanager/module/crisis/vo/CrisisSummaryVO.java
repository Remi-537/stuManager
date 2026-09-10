package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机处置总结响应模型
 *
 * <p>用于详情接口的 summary 字段与 POST /crisis/summary 的返回：复盘四段式（原因分析/处置经过/经验教训/改进措施）+ 总结人/时间。</p>
 *
 * <p>summaryByName 由 XML LEFT JOIN sys_user 带出。总结与事件是一对一（唯一键 uk_incident），
 * Service 用「查到就覆盖更新、没有就插入」的 upsert 实现可反复修改的复盘文档——所以四段内容重复提交时整篇替换。</p>
 *
 * <p>第 26 课知识点：一对一关系用唯一键表达，不额外建关联表；文档可反复修改时不因「已到终态」拒绝写入。</p>
 */
@Data
public class CrisisSummaryVO {

    /** 总结主键；数据来源：crisis_summary.id；非空 */
    private Long id;

    /** 事件ID（→crisis_incident.id，唯一，一事件一份总结）；数据来源：crisis_summary.incident_id；非空 */
    private Long incidentId;

    /** 原因分析（复盘第一段）；长度上限 2000 字符；数据来源：crisis_summary.cause_analysis；可空（列允许 NULL） */
    private String causeAnalysis;

    /** 处置经过与结果（复盘第二段）；长度上限 2000 字符；数据来源：crisis_summary.handling_process；可空 */
    private String handlingProcess;

    /** 经验教训（复盘第三段）；长度上限 2000 字符；数据来源：crisis_summary.lesson；可空 */
    private String lesson;

    /** 改进措施（复盘第四段）；长度上限 2000 字符；数据来源：crisis_summary.improvement；可空 */
    private String improvement;

    /** 总结人用户ID（→sys_user.id，取登录人）；数据来源：crisis_summary.summary_by；非空 */
    private Long summaryBy;

    /** 总结人姓名；数据来源：XML LEFT JOIN sys_user.real_name（别名 summary_by_name）；总结账号缺失时为 null */
    private String summaryByName;

    /** 总结时间（每次提交覆盖更新）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_summary.summary_time；非空 */
    private LocalDateTime summaryTime;

    /** 创建时间（首次复盘落库时间，后续覆盖更新不变）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_summary.create_time；非空 */
    private LocalDateTime createTime;
}
