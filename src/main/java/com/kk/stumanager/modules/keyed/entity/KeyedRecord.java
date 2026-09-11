package com.kk.stumanager.modules.keyed.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重点学生跟踪帮扶记录实体：与 keyed_record 表一一对应。
 *
 * 【append-only 时间线】与 crisis_action 同源：只有 insert + 查询，
 * 没有 update/delete——帮扶过程是事后回溯与责任认定的证据，改了就失去追溯价值。
 */
@Data
public class KeyedRecord {

    /** 主键 */
    private Long id;

    /** 重点档案ID（→keyed_student.id） */
    private Long keyedId;

    /** 帮扶时间 */
    private LocalDateTime recordTime;

    /** 帮扶内容（必填） */
    private String content;

    /** 帮扶人用户ID（取登录人，不信前端） */
    private Long helperId;

    /** 帮扶效果（可空） */
    private String effect;

    /** 创建时间 */
    private LocalDateTime createTime;
}