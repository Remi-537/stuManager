package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

/**
 * 统计项 VO：一行 = 一个分组（如"心理危机：3 起"）。
 *
 * 【知识点：GROUP BY 的返回形状】聚合查询返回的不是实体，而是"维度值 + 计数"两列，
 * 所以专门建一个轻量 VO 承接。code 用 String 是因为学院分组的 code 是学院 id 的字符串，
 * 而类型/等级分组的 code 是枚举码——统一成字符串，前端渲染不用分支。
 */
@Data
public class CrisisStatsItemVO {

    /** 维度值（类型码/等级码/学院ID 的字符串形式） */
    private String code;

    /** 维度名称（类型名/等级名/学院名） */
    private String name;

    /** 计数 */
    private Long count;
}
