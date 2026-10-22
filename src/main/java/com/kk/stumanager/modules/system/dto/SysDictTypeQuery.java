package com.kk.stumanager.modules.system.dto;

import lombok.Data;

/**
 * 系统字典类型分页查询条件
 *
 * GET 查询参数自动绑定（@ModelAttribute），用于字典类型分页列表接口。
 *
 * 字段均可选：null 或空串 = 不限制。
 */
@Data
public class SysDictTypeQuery {

    /** 关键字（可空=不限制）：类型编码 / 类型名称模糊匹配 */
    /** 业务字段：keyword */
    private String keyword;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
