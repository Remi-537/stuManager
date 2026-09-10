package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

/**
 * 测评方案分页查询条件
 *
 * 供 GET /assess/scheme/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。
 *
 * 方案全院统一，所有角色看同一套方案列表，因此本条件类没有数据范围字段
 * （对比测评结果查询条件：排名是敏感数据，须按角色限定范围）。
 */
@Data
public class AssessSchemeQuery {

    /** 方案名称模糊（可空，空 = 不限） */
    private String name;

    /** 学年，如「2025-2026」（可空，空 = 不限） */
    private String academicYear;

    /** 学期：1上 2下（可空，空 = 不限） */
    private Integer term;

    /** 状态：0草稿 1启用 2锁定（可空，空 = 不限） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;
}
