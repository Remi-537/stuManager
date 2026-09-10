package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 系统字典类型分页查询条件
 *
 * <p>GET 查询参数自动绑定（@ModelAttribute），用于字典类型分页列表接口。</p>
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

    /** 关键字（可空=不限制）：类型编码 / 类型名称，来自 sys_dict_type.dict_code、dict_name 的 LIKE 模糊匹配 */
    private String keyword;

    /** 页码（可空，Service 默认 1；取值范围 ≥1，小于 1 时收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10；取值范围 ≥1，小于 1 时收敛为 10，大于 100 时收敛为 100） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize；Mapper 仅在 pageSize != null 时拼 LIMIT #{offset}, #{pageSize}（包装类型：空串绑成 null 不报错） */
    private Long offset;
}