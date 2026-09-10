package com.kk.stumanager.modules.system.dto;

import lombok.Data;

/**
 * 系统操作日志分页查询条件
 *
 * GET 查询参数自动绑定（@ModelAttribute），用于操作日志分页列表接口。
 */
@Data
public class SysOperLogQuery {

    /** 关键字（可空=不限制）：模块 / 动作 / 操作人账号模糊匹配 */
    private String keyword;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;
}
