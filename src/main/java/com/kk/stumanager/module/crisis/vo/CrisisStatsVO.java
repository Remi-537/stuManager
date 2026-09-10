package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.util.List;

/**
 * 危机统计总览响应模型
 *
 * <p>用于 GET /crisis/stats：事件总数 + 三个维度的分组统计（类型 / 等级 / 学院）。</p>
 *
 * <p>统计口径与列表接口完全一致（共用 XML 的 scope 片段，同一套筛选条件与数据范围），
 * 避免「看得到列表看不到统计」。</p>
 *
 * <p>第 26 课知识点「为什么一次返回三个维度」：态势看板要同时看「哪类事件多」「严重程度分布」
 * 「哪个学院高发」，分三个接口会让前端串行三次请求；一次组装返回，Service 内跑三条 GROUP BY（都很轻）。</p>
 */
@Data
public class CrisisStatsVO {

    /** 事件总数（当前筛选条件 + 当前数据范围内）；取值范围 ≥0；数据来源：XML findCountByQuery（COUNT(*)）；基本类型 long，不可能为 null（无数据时为 0） */
    private long total;

    /** 按类型分组；元素类型 CrisisStatsItemVO（code=类型码 1~6、name=类型文案、count=计数）；数据来源：XML countGroupByType，按 count 降序、类型码升序；无数据时为空数组（非 null） */
    private List<CrisisStatsItemVO> byType;

    /** 按等级分组；元素类型 CrisisStatsItemVO（code=等级码 1~4、name=等级文案、count=计数）；数据来源：XML countGroupByLevel，按等级码升序；无数据时为空数组（非 null） */
    private List<CrisisStatsItemVO> byLevel;

    /** 按学院分组；元素类型 CrisisStatsItemVO（code=学院ID字符串、name=学院名、count=计数）；数据来源：XML countGroupByCollege，LEFT JOIN edu_college，按 count 降序；无数据时为空数组（非 null） */
    private List<CrisisStatsItemVO> byCollege;
}
