package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 操作日志分页查询条件。
 */
@Data
public class SysOperLogQuery {

    /** 关键字：模块/动作/操作人，模糊匹配（可空） */
    private String keyword;

    /** 页码 */
    private Integer pageNum;

    /** 每页条数 */
    private Integer pageSize;

    /** 内部字段：LIMIT 偏移量（包装类型） */
    private Long offset;
}
