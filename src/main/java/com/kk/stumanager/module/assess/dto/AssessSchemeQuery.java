package com.kk.stumanager.module.assess.dto;

import lombok.Data;

/**
 * 方案分页查询条件（方案全院统一，无数据范围字段）。
 */
@Data
public class AssessSchemeQuery {

    /** 方案名称模糊 */
    private String name;

    /** 学年（如 2025-2026） */
    private String academicYear;

    /** 学期：1上 2下（null=全部） */
    private Integer term;

    /** 状态：0草稿 1启用 2锁定（null=全部） */
    private Integer status;

    private Integer pageNum;
    private Integer pageSize;

    /** 偏移量（Service 计算） */
    private Long offset;
}
