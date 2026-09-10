package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 学院分页查询条件
 *
 * <p>供 GET /edu/college/page 与 GET /edu/college/options 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）；
 * offset 由 Service 计算，前端无需传入。</p>
 */
@Data
public class EduCollegeQuery {

    /** 关键字：可空（null 或空串都不过滤）；对 edu_college.college_name / edu_college.college_code 做 LIKE '%keyword%' 模糊匹配 */
    private String keyword;

    /** 页码：可空，默认 1；取值范围 ≥1（为 null 或小于 1 时 Service 兜底为 1） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100（为 null 或小于 1 时兜底为 10，大于 100 时收敛为 100）。
     *  注意：/edu/college/options 内部传 500，Service 收敛后实际最多 100 条（待确认：Controller 注释写「最多 500 条」） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——page 一律 setDeleted(0)（只查未删除），传其他值会被覆盖；
     *  XML 条件 AND deleted = #{deleted}（为 null 时不过滤）。
     *  （待确认：ServiceImpl 注释称「回收站视图由 Controller 显式传 deleted=1」，但当前 Service 无条件覆盖为 0，未找到回收站入口） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（XML 中仅在 pageSize 非 null 时拼接 LIMIT） */
    private Long offset;
}
