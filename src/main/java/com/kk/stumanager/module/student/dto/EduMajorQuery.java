package com.kk.stumanager.module.student.dto;

import lombok.Data;

/**
 * 专业分页查询条件（手写 SQL 风格）。
 */
@Data
public class EduMajorQuery {

    /** 关键字：专业编码 / 专业名称，模糊匹配（可空） */
    private String keyword;

    /** 所属学院 ID（可空 = 全部学院） */
    private Long collegeId;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 删除状态：0正常 1已删除（可空，Service 默认 0） */
    private Integer deleted;

    /** 内部计算字段：LIMIT 偏移量（包装类型） */
    private Long offset;
}
