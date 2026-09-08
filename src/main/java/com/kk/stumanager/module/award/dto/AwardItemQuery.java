package com.kk.stumanager.module.award.dto;

import lombok.Data;

/**
 * 奖项分页查询条件。
 * 奖项本身是"全校发布"的数据，不按学院过滤（与综测方案同口径）；
 * 这里只有业务筛选条件 + 分页字段。
 */
@Data
public class AwardItemQuery {

    /** 奖项类型：1奖学金 2荣誉称号 3单项奖 */
    private Integer itemType;

    /** 状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消 */
    private Integer status;

    /** 评选学年，如 2025-2026 */
    private String academicYear;

    /** 奖项名称模糊 */
    private String keyword;

    private Integer pageNum;
    private Integer pageSize;

    /** 偏移量（Service 计算） */
    private Long offset;
}
