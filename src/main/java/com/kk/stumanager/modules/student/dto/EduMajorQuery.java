package com.kk.stumanager.modules.student.dto;

import lombok.Data;

/**
 * 专业分页查询条件
 *
 * 供 GET /edu/major/page 使用（@ModelAttribute 绑定，按字段展开为 query 参数）。
 *
 * 该接口不做数据权限过滤，collegeId 是纯前端筛选条件。
 */
@Data
public class EduMajorQuery {

    /** 关键字：可空；按专业编码/名称模糊匹配 */
    /** 业务字段：keyword */
    private String keyword;

    /** 所属学院 ID：可空；按所属学院筛选 */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 页码：可空，默认 1；小于 1 时按 1 处理 */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100，超过 100 按 100 处理 */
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
