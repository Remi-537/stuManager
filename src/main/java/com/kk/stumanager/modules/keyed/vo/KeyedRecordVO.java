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
    private Long id;

    /** 重点档案ID */
    private Long keyedId;

    /** 帮扶时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime recordTime;

    /** 帮扶内容 */
    private String content;

    /** 帮扶人姓名；联表带出 */
    private String helperName;

    /** 帮扶效果；可空 */
    private String effect;

    /** 创建时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}