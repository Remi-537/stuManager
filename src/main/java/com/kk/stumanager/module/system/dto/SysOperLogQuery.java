package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 系统操作日志分页查询条件
 *
 * <p>GET 查询参数自动绑定（@ModelAttribute），用于操作日志分页列表接口。</p>
 */
@Data
public class SysOperLogQuery {

    /** 关键字（可空=不限制）：模块 / 动作 / 操作人账号，来自 sys_oper_log.module、action、username 的 LIKE 模糊匹配 */
    private String keyword;

    /** 页码（可空，Service 默认 1；取值范围 ≥1，小于 1 时收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10；取值范围 ≥1，小于 1 时收敛为 10，大于 100 时收敛为 100） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize；Mapper 仅在 pageSize != null 时拼 LIMIT #{offset}, #{pageSize}（包装类型） */
    private Long offset;
}
