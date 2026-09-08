package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事件详情 VO：列表字段 + 完整描述 + 处置时间线 + 总结复盘。
 *
 * 【知识点：详情接口为什么单独建 VO】列表要"轻"（只带展示字段），详情要"全"
 * （描述全文 + 时间线 + 总结）。用一个 VO 硬凑会出现"列表接口也返回 2000 字描述"的浪费。
 * 所以宁可两个 VO：CrisisIncidentVO（列表）+ CrisisIncidentDetailVO（详情）。
 */
@Data
public class CrisisIncidentDetailVO {

    private Long id;

    private String incidentNo;

    private Integer incidentType;

    private String incidentTypeText;

    private Integer incidentLevel;

    private String incidentLevelText;

    private String title;

    private LocalDateTime occurTime;

    private String location;

    private String description;

    private Long studentId;

    private String studentName;

    private String className;

    private String collegeName;

    private String involveStudentIds;

    private Long reporterId;

    private String reporterName;

    private LocalDateTime reportTime;

    private Integer status;

    private String statusText;

    /** 处置结论（标记已处置时写入） */
    private String conclusion;

    private LocalDateTime createTime;

    /** 处置时间线（按 action_time 正序） */
    private List<CrisisActionVO> actions;

    /** 处置总结（未复盘时为 null） */
    private CrisisSummaryVO summary;
}
