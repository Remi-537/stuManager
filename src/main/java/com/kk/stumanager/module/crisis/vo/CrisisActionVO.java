package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置记录 VO（时间线的一项）。
 * executorName 由 XML JOIN sys_user 带出——前端时间轴直接显示"谁在什么时候做了什么"。
 */
@Data
public class CrisisActionVO {

    private Long id;

    private Long incidentId;

    private LocalDateTime actionTime;

    private String measure;

    private Long executorId;

    /** 执行人姓名（JOIN 带出） */
    private String executorName;

    private String effect;

    private LocalDateTime createTime;
}
