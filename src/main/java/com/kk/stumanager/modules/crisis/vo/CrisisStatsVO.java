package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

import java.util.List;

/**
 * 危机统计总览响应模型
 *
 * 用于 GET /crisis/stats：事件总数 + 三个维度的分组统计（类型 / 等级 / 学院）。
 *
 * 统计口径与列表接口完全一致（同一套筛选条件与数据范围），避免「看得到列表看不到统计」。
 * 一次返回三个维度，前端不用串行请求三次；Service 内跑三条分组查询，都很轻。
 */
@Data
public class CrisisStatsVO {

    /** 事件总数（当前筛选条件与数据范围内），≥0；无数据时为 0 */
    /** 总记录数 */
    private long total;

    /** 按类型分组，元素为 CrisisStatsItemVO；无数据时为空数组 */
    /** 业务字段：byType */
    private List<CrisisStatsItemVO> byType;

    /** 按等级分组，元素为 CrisisStatsItemVO；无数据时为空数组 */
    /** 业务字段：byLevel */
    private List<CrisisStatsItemVO> byLevel;

    /** 按学院分组，元素为 CrisisStatsItemVO；无数据时为空数组 */
    /** 业务字段：byCollege */
    private List<CrisisStatsItemVO> byCollege;
}
