package com.kk.stumanager.module.system.dto;

import lombok.Data;

@Data
public class SysDictDataQuery {

    /** 字典编码 */
    private String dictCode;

    /** 关键字：类型编码 / 类型名称，模糊匹配（可空） */
    private String keyword;

    /** 页码（从 1 开始，可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 内部计算字段：LIMIT 偏移量 = (pageNum-1)*pageSize，Service 填充（包装类型：空串绑成 null 不报错） */
    private Long offset;

}
