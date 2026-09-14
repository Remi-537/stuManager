package com.kk.stumanager.modules.media.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 宣传作品分页查询（第 48 课）。
 */
@Data
public class MediaArticleQuery {

    /** 平台筛选（可空） */
    private Long platformId;

    /** 级别筛选（可空，字符串精确匹配） */
    private String level;

    /** 标题/作者关键字（可空，模糊） */
    private String keyword;

    /** 发布时间范围起（可空，YYYY-MM-DD） */
    private LocalDate startDate;

    /** 发布时间范围止（可空） */
    private LocalDate endDate;

    /** 页码（可空默认 1） */
    private Integer pageNum;

    /** 每页条数（可空默认 10，上限 100） */
    private Integer pageSize;

    /** @ignore 内部字段：Service 按登录人算好的学院范围（admin=null 全量；无学院=-1 恒不匹配） */
    private Long filterCollegeId;

    /** @ignore 内部字段：Service 写入的分页偏移，前端勿传 */
    private Long offset;
}
