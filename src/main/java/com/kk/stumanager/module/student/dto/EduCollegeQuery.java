package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 学院分页查询条件（手写 SQL 风格：offset 由 Service 计算）。
 */
@Data
public class EduCollegeQuery {

    /** 关键字：学院编码 / 学院名称，模糊匹配（可空） */
    private String keyword;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 删除状态：0正常 1已删除（可空，Service 默认 0 = 只查未删除；回收站视图显式传 1） */
    private Integer deleted;

    /** 内部计算字段：LIMIT 偏移量 = (pageNum-1)*pageSize（包装类型防空串报错） */
    private Long offset;
}
