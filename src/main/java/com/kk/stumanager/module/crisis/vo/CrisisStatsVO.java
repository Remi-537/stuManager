package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.util.List;

/**
 * 统计总览 VO：总数 + 三个维度的分组统计（类型 / 等级 / 学院）。
 *
 * 【为什么一次返回三个维度】态势看板要同时看"哪类事件多""严重程度分布""哪个学院高发"，
 * 分三个接口会让前端串行三次请求；一次组装返回，Service 内跑三条 GROUP BY（都很轻）。
 */
@Data
public class CrisisStatsVO {

    /** 事件总数（当前数据范围内） */
    private long total;

    /** 按类型分组 */
    private List<CrisisStatsItemVO> byType;

    /** 按等级分组 */
    private List<CrisisStatsItemVO> byLevel;

    /** 按学院分组 */
    private List<CrisisStatsItemVO> byCollege;
}
