package com.kk.stumanager.modules.system.dto;

import lombok.Data;

/**
 * 系统字典数据分页查询条件
 *
 * GET 查询参数自动绑定（@ModelAttribute），用于字典数据分页列表接口。
 */
@Data
public class SysDictDataQuery {

    /** 所属字典类型编码筛选（可空=全部；如 gender / leave_type） */
    /** 业务字段：dictCode */
    private String dictCode;

    /** 关键字（可空=不限制）：展示标签 / 存储值模糊匹配 */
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
