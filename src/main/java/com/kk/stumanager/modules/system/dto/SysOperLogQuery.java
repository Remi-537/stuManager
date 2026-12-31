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
    /** 业务字段：keyword */
    private String keyword;

    /** 操作结果，1 为成功，0 为失败。 */
    private Integer result;

    /** 登录视图只查询可归属现有账号的登录记录。 */
    private Boolean loginOnly;

    /** 操作分类排除登录事件；未指定分类时仍查询完整审计记录。 */
    private Boolean operationOnly;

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
