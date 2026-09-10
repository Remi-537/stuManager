package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

/**
 * 危机统计项响应模型
 *
 * <p>一行 = 一个分组（如「心理危机：3 起」）；作为 CrisisStatsVO 的 byType / byLevel / byCollege 元素。</p>
 *
 * <p>第 26 课知识点「GROUP BY 的返回形状」：聚合查询返回的不是实体，而是「维度值 + 计数」两列，
 * 所以专门建一个轻量 VO 承接。code 用 String 是因为学院分组的 code 是学院 id 的字符串，
 * 而类型/等级分组的 code 是枚举码——统一成字符串，前端渲染不用分支。</p>
 */
@Data
public class CrisisStatsItemVO {

    /** 维度值（字符串形式）；取值 类型分组=类型码「1」~「6」、等级分组=等级码「1」~「4」、学院分组=学院ID字符串；数据来源：XML SELECT CAST(... AS CHAR) AS code；学院分组中事件 college_id 为 null 时该字段为 null（与 name=「未知学院」对应） */
    private String code;

    /** 维度名称（类型名/等级名/学院名）；取值 类型名=人身安全/心理危机/舆情/公共卫生/自然灾害/其他，等级名=一般/较大/重大/特别重大，学院名=edu_college.college_name；数据来源：类型与等级由 Service 用 CrisisType/CrisisLevel 翻译（未知码兜底「未知」），学院由 XML LEFT JOIN 带出（无匹配为常量「未知学院」）；非空 */
    private String name;

    /** 分组计数；取值范围 ≥1；数据来源：XML COUNT(*) AS count（GROUP BY 分组计数）；非空 */
    private Long count;
}
