package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机处置总结响应模型
 *
 * 用于详情接口的 summary 字段与 POST /crisis/summary 的返回：
 * 复盘四段式（原因分析/处置经过/经验教训/改进措施）+ 总结人/时间。
 *
 * summaryByName 联表带出；总结与事件一对一，Service 用「查到就覆盖、没有就插入」的 upsert
 * 实现可反复修改的复盘文档——四段内容重复提交时整篇替换。
 */
@Data
public class CrisisSummaryVO {

    /** 总结主键 */
    /** 记录ID */
    private Long id;

    /** 事件ID（一事件一份总结） */
    /** 业务字段：incidentId */
    private Long incidentId;

    /** 原因分析（复盘内容），最长 2000 个字符；可空 */
    /** 业务字段：causeAnalysis */
    private String causeAnalysis;

    /** 处置经过与结果（复盘内容），最长 2000 个字符；可空 */
    /** 业务字段：handlingProcess */
    private String handlingProcess;

    /** 经验教训（复盘内容），最长 2000 个字符；可空 */
    /** 业务字段：lesson */
    private String lesson;

    /** 改进措施（复盘内容），最长 2000 个字符；可空 */
    /** 业务字段：improvement */
    private String improvement;

    /** 总结人用户ID（取登录人） */
    /** 业务字段：summaryBy */
    private Long summaryBy;

    /** 总结人姓名；联表带出，未关联时为 null */
    /** 业务字段：summaryByName */
    private String summaryByName;

    /** 总结时间（每次提交覆盖更新），格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：summaryTime */
    private LocalDateTime summaryTime;

    /** 创建时间（首次复盘落库时间，后续覆盖不变），格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
