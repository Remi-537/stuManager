package com.kk.stumanager.module.aid.dto;

import lombok.Data;

/**
 * 资助项目分页查询条件
 *
 * <p>对应接口：GET /aid/fund/page（资助项目分页，全员可见）。
 *
 * <p>内部计算字段 offset 用包装类型 Long（空串可绑 null 不报错，踩坑 #14.5）；
 * 本页不做数据权限过滤（项目全员可见），故没有 collegeId/classIds 等范围字段。
 */
@Data
public class AidFundItemQuery {

    /** 项目名称模糊匹配（可空，null 或空串不参与过滤；来源：aid_fund_item.item_name LIKE %keyword%） */
    private String keyword;

    /** 项目类型筛选（可空，null 或空串不参与过滤；字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款；来源：aid_fund_item.fund_type 精确匹配） */
    private String fundType;

    /** 项目状态筛选（可空，null=全部；0草稿 1报名中 2评审中 3已结束；来源：aid_fund_item.status 精确匹配，字典取自 AidFundStatus 枚举；前端"可选项目"下拉恒传 1报名中） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——逻辑删除标记，Service 恒置 0；注：AidFundItemMapper.xml 的 WHERE 已硬编码 deleted = 0，该字段当前不参与 SQL 拼装 */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize */
    private Long offset;
}
