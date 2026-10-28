package com.kk.stumanager.modules.enlist.dto;

import lombok.Data;

/**
 * 政审统计查询入参（分页与导出共用）。
 *
 * classNames / collegeName 为服务端数据范围字段：Controller 绑定后一律被
 * Service.applyPoliticalScope 按登录人角色覆盖，外部传参无效。
 */
@Data
public class EnlistPoliticalQuery {

    /** 应征年份（yyyy，可空） */
    private String applyYear;

    /** 关键词：模糊匹配学院/班级/班主任/政审学生/运单号（可空） */
    private String keyword;

    /** 页码（可空，默认 1） */
    private Integer pageNum;

    /** 页大小（可空，默认 10） */
    private Integer pageSize;

    /** SQL 分页偏移（Service 计算） */
    private Long offset;

    // ===== 数据范围（服务端写入，请求传入无效） =====

    /** 辅导员：只看本班（班级名称集合，对应导入行的班级文本） */
    private java.util.List<String> classNames;

    /** 书记/院长：只看本院（学院名称） */
    private String collegeName;
}
