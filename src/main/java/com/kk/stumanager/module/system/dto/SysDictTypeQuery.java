package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 字典类型分页查询条件（GET 查询参数自动绑定）。
 *
 * <p>要点（对照 SysUserQuery 的套路）：</p>
 * <ul>
 *   <li>字段均可选：null = 不限制（Mapper 动态 SQL 用 &lt;if&gt; 拼条件）；</li>
 *   <li>pageNum/pageSize 由前端传，offset 由 Service 计算（(pageNum-1)*pageSize）；</li>
 *   <li>offset 是"内部计算字段"，前端无需传。</li>
 * </ul>
 */
@Data
public class SysDictTypeQuery {

    /** 关键字：类型编码 / 类型名称，模糊匹配（可空） */
    private String keyword;

    /** 页码（从 1 开始，可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 内部计算字段：LIMIT 偏移量 = (pageNum-1)*pageSize，Service 填充（包装类型：空串绑成 null 不报错） */
    private Long offset;
}
