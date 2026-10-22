package com.kk.stumanager.modules.org.dto;

import lombok.Data;

/**
 * 组织树查询条件
 *
 * 组织树不分页（一次性取全量后由 Service 组装 children）；
 * 学院范围是内部字段——除 admin 外所有人都只看本院（院级口径）。
 */
@Data
public class OrgUnitQuery {

    /** 名称/编号模糊匹配（可空，不传不参与过滤） */
    /** 业务字段：keyword */
    private String keyword;

    /** 类型筛选（可空，1社团 2学生会） */
    /** 业务字段：unitType */
    private Integer unitType;

    /** 状态筛选（可空，1正常 2已解散） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /**
     * 内部字段（前端勿传，Service 填充）：数据范围——本院 ID（admin 不填=全量）
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;
}
