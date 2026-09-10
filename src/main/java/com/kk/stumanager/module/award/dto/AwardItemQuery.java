package com.kk.stumanager.module.award.dto;

import lombok.Data;

/**
 * 奖项分页查询条件
 *
 * <p>供 GET /award/item/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。</p>
 *
 * <p>奖项本身是「全校发布」的数据，不按学院过滤（与综测方案同口径），
 * 这里只有业务筛选条件 + 分页字段，没有数据范围字段。</p>
 *
 * <p>第 25 课知识点：奖项状态机主干单向 + 一条「取消」旁路——
 * 草稿(0) → 申报中(1) → 学院审核中(2) → 学校审定中(3) → 公示中(4) → 已结束(5)，前三个业务态可 → 已取消(6)。</p>
 */
@Data
public class AwardItemQuery {

    /** 奖项类型筛选：1奖学金 2荣誉称号 3单项奖；可空（null = 全部）；精确匹配 award_item.item_type；数据来源：query 参数 itemType（前端筛选条件） */
    private Integer itemType;

    /** 状态筛选：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消（AwardItemStatus 枚举）；可空（null = 全部）；精确匹配 award_item.status；数据来源：query 参数 status（前端筛选条件） */
    private Integer status;

    /** 评选学年筛选，如「2025-2026」；格式 字符串「起始年-结束年」；可空（空 = 不限）；精确匹配 award_item.academic_year；数据来源：query 参数 academicYear（前端筛选条件） */
    private String academicYear;

    /** 奖项名称模糊：可空（空 = 不限）；XML 以 award_item.item_name LIKE '%关键字%' 匹配；数据来源：query 参数 keyword（前端关键字输入框） */
    private String keyword;

    /** 页码：可空，默认 1；取值范围 ≥1（Service 兜底：null 或 <1 一律置 1）；数据来源：query 参数 pageNum（前端分页组件） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1~100（Service 兜底：null 或 <1 置 10，>100 收敛为 100）；数据来源：query 参数 pageSize（前端分页组件） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（强转 long 防大页码溢出）；为 null 时 XML 不拼 LIMIT；本条件类无数据范围字段；数据来源：Service 分页兜底后计算（(pageNum-1)*pageSize） */
    private Long offset;
}
