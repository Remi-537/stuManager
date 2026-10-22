package com.kk.stumanager.modules.student.dto;

import lombok.Data;

/**
 * 班级分页查询条件
 *
 * 供 GET /edu/class/page 与 GET /edu/class/export 使用（@ModelAttribute 绑定，按字段展开为 query 参数）。
 *
 * 与专业查询的区别：多了 majorId（所属专业）、grade（年级）两个过滤条件。
 *
 * 该接口不做数据权限过滤，collegeId / majorId / grade 都是纯前端筛选条件。
 */
@Data
public class EduClassQuery {

    /** 关键字：可空；按班级编码/名称模糊匹配 */
    /** 业务字段：keyword */
    private String keyword;

    /** 所属学院 ID：可空；按所属学院筛选 */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 所属专业 ID：可空；按所属专业筛选 */
    /** 业务字段：majorId */
    private Long majorId;

    /** 年级：可空；如 2024 */
    /** 业务字段：grade */
    private String grade;

    /** 页码：可空，默认 1；小于 1 时按 1 处理；导出接口不分页 */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100，超过 100 按 100 处理；导出接口不分页 */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /** 删除状态：可空；0正常 1已删除，当前接口仅返回未删除数据 */
    /** 业务字段：deleted */
    private Integer deleted;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量。
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
