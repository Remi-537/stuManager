package com.kk.stumanager.modules.org.dto;

import lombok.Data;

/**
 * 组织成员分页查询条件
 */
@Data
public class OrgMemberQuery {

    /** 姓名/学号模糊匹配（可空，不传不参与过滤） */
    private String keyword;

    /** 状态筛选（可空，1在册 2已退出；不传=全部） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：组织 ID（来自路径参数）
     *
     * @ignore
     */
    private Long unitId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    private Long offset;
}
