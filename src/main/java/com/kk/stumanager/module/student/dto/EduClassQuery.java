package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 班级分页查询条件
 *
 * <p>供 GET /edu/class/page 与 GET /edu/class/export 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）；
 * offset 由 Service 计算，前端无需传入。</p>
 *
 * <p>与专业查询的区别：多了 majorId（所属专业）、grade（年级）两个过滤条件。</p>
 *
 * <p>该接口不做数据权限过滤（EduClassServiceImpl 未调用 applyScope），三个 ID/年级条件都是纯前端筛选条件。</p>
 */
@Data
public class EduClassQuery {

    /** 关键字：可空（null 或空串都不过滤）；对 edu_class.class_name / edu_class.class_code 做 LIKE '%keyword%' 模糊匹配 */
    private String keyword;

    /** 所属学院 ID：可空（null=全部学院）；精确匹配 edu_class.college_id；纯前端筛选条件（本接口不做数据权限，不会被覆盖） */
    private Long collegeId;

    /** 所属专业 ID：可空（null=全部专业）；精确匹配 edu_class.major_id；纯前端筛选条件（本接口不做数据权限，不会被覆盖） */
    private Long majorId;

    /** 年级：可空（null 或空串都不过滤）；精确匹配 edu_class.grade（VARCHAR(10)，如 2024） */
    private String grade;

    /** 页码：可空，默认 1；取值范围 ≥1（为 null 或小于 1 时 Service 兜底为 1）；导出接口内部将其置 null（不分页） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100（为 null 或小于 1 时兜底为 10，大于 100 时收敛为 100，架构文档 9.2 防超大分页拖库）；导出接口内部将其置 null（不分页） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——page/export 一律 setDeleted(0)（只查未删除），传其他值会被覆盖；
     *  XML 条件 AND c.deleted = #{deleted}（为 null 时不过滤） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（XML 中仅在 pageSize 非 null 时拼接 LIMIT）；导出时置 null */
    private Long offset;
}
