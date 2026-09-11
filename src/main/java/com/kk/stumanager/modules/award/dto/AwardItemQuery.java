package com.kk.stumanager.modules.award.dto;

import lombok.Data;

/**
 * 奖项分页查询条件
 *
 * 供 GET /award/item/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。
 *
 * 奖项是本院发布的数据，不按学院过滤（与综测方案同口径），无数据范围字段，
 * 这里只有业务筛选条件 + 分页字段。
 *
 * 状态机主干单向 + 一条「取消」旁路：草稿(0) → 申报中(1) → 学院审核中(2) → 学院复审中(3)
 * → 公示中(4) → 已结束(5)，前三个业务态可 → 已取消(6)。
 */
@Data
public class AwardItemQuery {

    /** 奖项类型：1奖学金 2荣誉称号 3单项奖；null=全部 */
    private Integer itemType;

    /** 状态：0草稿 1申报中 2学院审核中 3学院复审中 4公示中 5已结束 6已取消；null=全部 */
    private Integer status;

    /** 评选学年，如「2025-2026」；null=不限 */
    private String academicYear;

    /** 奖项名称模糊匹配；null=不限 */
    private String keyword;

    /** @ignore 内部字段：Service 按登录人写入的学院范围（前端传了也覆盖），null=不过滤(admin) */
    private Long filterCollegeId;

    /** 页码，默认 1；小于 1 时按 1 处理 */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;
}
