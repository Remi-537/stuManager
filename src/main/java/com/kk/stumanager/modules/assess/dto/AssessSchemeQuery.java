package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

/**
 * 测评方案分页查询条件
 *
 * 供 GET /assess/scheme/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。
 *
 * 第 43 课"方案院级化"：方案不再是全校公共信息——列表按归属学院收敛
 * （dean/secretary/辅导员/学生侧=本院，admin 全量兜底），因此本条件类新增数据范围
 * 内部字段 filterCollegeId（Service 填充、前端不可传，防止越权改范围）。
 */
@Data
public class AssessSchemeQuery {

    /** 方案名称模糊（可空，空 = 不限） */
    /** 姓名 */
    private String name;

    /** 学年，如「2025-2026」（可空，空 = 不限） */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 学期：1上 2下（可空，空 = 不限） */
    /** 业务字段：term */
    private Integer term;

    /** 状态：0草稿 1启用 2锁定（可空，空 = 不限） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /**
     * 内部字段（前端勿传，Service 填充）：数据范围——归属学院；
     * admin 恒 null 不限，其余=本院，拿不到学院落 -1 恒不匹配（踩坑 #22）
     *
     * @ignore
     */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
