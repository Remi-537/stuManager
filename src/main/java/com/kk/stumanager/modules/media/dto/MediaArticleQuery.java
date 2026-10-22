package com.kk.stumanager.modules.media.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 宣传作品分页查询（第 48 课）。
 */
@Data
public class MediaArticleQuery {

    /** 平台筛选（可空） */
    /** 业务字段：platformId */
    private Long platformId;

    /** 级别筛选（可空，字符串精确匹配） */
    /** 业务字段：level */
    private String level;

    /** 标题/作者关键字（可空，模糊） */
    /** 业务字段：keyword */
    private String keyword;

    /** 发布时间范围起（可空，YYYY-MM-DD） */
    /** 业务字段：startDate */
    private LocalDate startDate;

    /** 发布时间范围止（可空） */
    /** 业务字段：endDate */
    private LocalDate endDate;

    /** 页码（可空默认 1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空默认 10，上限 100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /** @ignore 内部字段：Service 按登录人算好的学院范围（admin=null 全量；无学院=-1 恒不匹配） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** @ignore 内部字段：Service 写入的分页偏移，前端勿传 */
    /** 业务字段：offset */
    private Long offset;
}
