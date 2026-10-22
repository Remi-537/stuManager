package com.kk.stumanager.modules.keyed.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 跟踪帮扶记录响应模型
 *
 * 用于 GET /keyed/{id} 详情中的 records 时间线（按帮扶时间正序）。
 */
@Data
public class KeyedRecordVO {

    /** 记录主键 */
    /** 记录ID */
    private Long id;

    /** 重点档案ID */
    /** 业务字段：keyedId */
    private Long keyedId;

    /** 帮扶时间，格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：recordTime */
    private LocalDateTime recordTime;

    /** 帮扶内容 */
    /** 业务字段：content */
    private String content;

    /** 帮扶人姓名；联表带出 */
    /** 业务字段：helperName */
    private String helperName;

    /** 帮扶效果；可空 */
    /** 业务字段：effect */
    private String effect;

    /** 创建时间，格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
