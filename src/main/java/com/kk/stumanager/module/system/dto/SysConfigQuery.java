package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 系统参数分页查询条件。
 */
@Data
public class SysConfigQuery {

    /** 关键字：参数键 / 参数值，模糊匹配（可空） */
    private String keyword;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 内部计算字段：LIMIT 偏移量（包装类型：空串绑 null 不报错——踩坑教训） */
    private Long offset;
}
