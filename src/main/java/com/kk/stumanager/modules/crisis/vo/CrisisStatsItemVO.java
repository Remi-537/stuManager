package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

/**
 * 危机统计项响应模型
 *
 * 一行 = 一个分组（如「心理危机：3 起」），作为 CrisisStatsVO 的 byType / byLevel / byCollege 元素。
 *
 * 聚合查询返回的是「维度值 + 计数」两列，故专门建轻量 VO 承接。
 * code 统一用字符串：类型/等级分组是枚举码，学院分组是学院ID，前端渲染不用分支。
 */
@Data
public class CrisisStatsItemVO {

    /** 维度值（字符串）：类型/等级分组为枚举码，学院分组为学院ID；学院为空时为 null */
    /** 业务字段：code */
    private String code;

    /** 维度名称：类型名/等级名/学院名；学院无匹配时为「未知学院」 */
    /** 姓名 */
    private String name;

    /** 分组计数，≥1 */
    /** 业务字段：count */
    private Long count;
}
