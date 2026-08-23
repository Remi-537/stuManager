package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 学院分页查询条件。
 *
 * 注意：MP 的 Page 分页自带 LIMIT/COUNT，不需要手算 offset——
 * 这是与阶段一查询 DTO 的最大区别。
 */
@Data
public class EduCollegeQuery {

    /** 关键字：学院编码 / 学院名称，模糊匹配（可空） */
    private String keyword;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;
}
