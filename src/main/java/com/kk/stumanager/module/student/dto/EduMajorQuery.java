package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 专业分页查询条件
 *
 * <p>供 GET /edu/major/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）；
 * offset 由 Service 计算，前端无需传入。</p>
 *
 * <p>该接口不做数据权限过滤（EduMajorServiceImpl.page 未调用 applyScope），collegeId 是纯前端筛选条件。</p>
 */
@Data
public class EduMajorQuery {

    /** 关键字：可空（null 或空串都不过滤）；对 edu_major.major_name / edu_major.major_code 做 LIKE '%keyword%' 模糊匹配 */
    private String keyword;

    /** 所属学院 ID：可空（null=全部学院）；精确匹配 edu_major.college_id；纯前端筛选条件（本接口不做数据权限，不会被覆盖） */
    private Long collegeId;

    /** 页码：可空，默认 1；取值范围 ≥1（为 null 或小于 1 时 Service 兜底为 1） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100（为 null 或小于 1 时兜底为 10，大于 100 时收敛为 100，架构文档 9.2 防超大分页拖库） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——page 一律 setDeleted(0)（只查未删除），传其他值会被覆盖；
     *  XML 条件 AND m.deleted = #{deleted}（为 null 时不过滤） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（XML 中仅在 pageSize 非 null 时拼接 LIMIT） */
    private Long offset;
}
