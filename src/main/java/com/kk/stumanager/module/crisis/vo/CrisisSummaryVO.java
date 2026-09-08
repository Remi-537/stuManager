package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置总结 VO（复盘四段式 + 总结人/时间）。
 */
@Data
public class CrisisSummaryVO {

    private Long id;

    private Long incidentId;

    private String causeAnalysis;

    private String handlingProcess;

    private String lesson;

    private String improvement;

    private Long summaryBy;

    /** 总结人姓名（JOIN 带出） */
    private String summaryByName;

    private LocalDateTime summaryTime;

    private LocalDateTime createTime;
}
