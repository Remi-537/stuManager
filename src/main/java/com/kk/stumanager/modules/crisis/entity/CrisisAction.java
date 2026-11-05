package com.kk.stumanager.modules.crisis.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置过程记录实体：与 crisis_action 表一一对应。
 *
 * 【设计说明：时间线数据的组织】一条处置记录 = 时间 + 措施 + 执行人 + 效果。
 * 查询时按 action_time 正序排列，前端渲染成时间轴（el-timeline）——
 * **时间线不是一张特殊的表，而是"同一张表按时间排序 + 前端换个组件渲染"**。
 * 这正是数据与展示分离：后端只管按序返回，展示形态由前端决定。
 */
@Data
public class CrisisAction {

    /** 主键 */
    private Long id;

    /** 事件ID（→crisis_incident.id） */
    private Long incidentId;

    /** 处置时间 */
    private LocalDateTime actionTime;

    /** 处置措施 */
    private String measure;

    /** 执行人用户ID */
    private Long executorId;

    /** 处置效果 */
    private String effect;

    /** 创建时间 */
    private LocalDateTime createTime;
}
