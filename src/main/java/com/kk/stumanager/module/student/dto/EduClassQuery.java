package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 班级分页查询条件（手写 SQL 风格）。
 *
 * 与专业查询的区别：多了 majorId（所属专业）、grade（年级）两个过滤条件。
 */
@Data
public class EduClassQuery {

    /** 关键字：班级编码 / 班级名称，模糊匹配（可空） */
    private String keyword;

    /** 所属学院 ID（可空 = 全部学院） */
    private Long collegeId;

    /** 所属专业 ID（可空 = 全部专业） */
    private Long majorId;

    /** 年级（可空 = 全部年级） */
    private String grade;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 删除状态：0正常 1已删除（可空，Service 默认 0） */
    private Integer deleted;

    /** 内部计算字段：LIMIT 偏移量（包装类型 Long——空串绑 null 不报错，见踩坑 14.5） */
    private Long offset;
}
