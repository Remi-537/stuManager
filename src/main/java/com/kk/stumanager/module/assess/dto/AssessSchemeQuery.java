package com.kk.stumanager.module.assess.dto;

import lombok.Data;

/**
 * 测评方案分页查询条件
 *
 * <p>供 GET /assess/scheme/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。</p>
 *
 * <p>方案是全院统一的「游戏规则」，所有角色看同一套方案列表，因此本条件类没有数据范围字段
 * （对比测评结果 AssessResultQuery 有 userId/collegeId/classIds：排名是敏感数据）。</p>
 *
 * <p>第 23 课知识点：不是所有列表都要 applyScope——先想清楚「这份数据是否因人而异」再决定加不加范围条件。</p>
 */
@Data
public class AssessSchemeQuery {

    /** 方案名称模糊：可空（空 = 不限）；XML 以 assess_scheme.name LIKE '%关键字%' 匹配；数据来源：query 参数 name（前端关键字输入框） */
    private String name;

    /** 学年精确筛选，如「2025-2026」；格式 字符串「起始年-结束年」；可空（空 = 不限）；精确匹配 assess_scheme.academic_year；数据来源：query 参数 academicYear（前端筛选条件） */
    private String academicYear;

    /** 学期筛选：1上 2下；可空（null = 全部）；精确匹配 assess_scheme.term；数据来源：query 参数 term（前端筛选条件） */
    private Integer term;

    /** 状态筛选：0草稿 1启用 2锁定（AssessSchemeStatus 枚举）；可空（null = 全部）；精确匹配 assess_scheme.status；数据来源：query 参数 status（前端筛选条件） */
    private Integer status;

    /** 页码：可空，默认 1；取值范围 ≥1（Service 兜底：null 或 <1 一律置 1）；数据来源：query 参数 pageNum（前端分页组件） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1~100（Service 兜底：null 或 <1 置 10，>100 收敛为 100）；数据来源：query 参数 pageSize（前端分页组件） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（强转 long 防大页码溢出）；为 null 时 XML 不拼 LIMIT；本条件类无数据范围字段；数据来源：Service 分页兜底后计算（(pageNum-1)*pageSize） */
    private Long offset;
}
