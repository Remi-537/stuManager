package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件列表项 VO。
 * 文案（typeText/levelText/statusText）由 Service 翻译；
 * studentName/className/collegeName/reporterName 由 XML JOIN 带出；
 * actionCount 由 XML 相关子查询带出（处置记录条数，一眼看出处置进度）。
 */
@Data
public class CrisisIncidentVO {

    private Long id;

    private String incidentNo;

    private Integer incidentType;

    /** 类型文案（Service 翻译） */
    private String incidentTypeText;

    private Integer incidentLevel;

    /** 等级文案（Service 翻译） */
    private String incidentLevelText;

    private String title;

    private LocalDateTime occurTime;

    private String location;

    private Long studentId;

    /** 主责学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    /** 学院名称（JOIN 带出） */
    private String collegeName;

    private Long reporterId;

    /** 上报人姓名（JOIN 带出） */
    private String reporterName;

    private LocalDateTime reportTime;

    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    /** 处置结论（标记已处置时写入；未处置为空） */
    private String conclusion;

    /** 处置记录条数（相关子查询） */
    private Integer actionCount;

    private LocalDateTime createTime;
}
