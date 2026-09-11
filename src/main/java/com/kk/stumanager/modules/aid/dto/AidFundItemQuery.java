package com.kk.stumanager.modules.aid.dto;

import lombok.Data;

/**
 * 资助项目分页查询条件
 *
 * 对应接口：GET /aid/fund/page（资助项目分页，全员可见）。
 */
@Data
public class AidFundItemQuery {

    /** 项目名称模糊匹配（可空，null 或空串不参与过滤） */
    private String keyword;

    /** @ignore 内部字段：Service 按登录人写入的学院范围（第 43 课项目院级化），null=不过滤(admin) */
    private Long filterCollegeId;

    /** 项目类型筛选（可空；字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款） */
    private String fundType;

    /** 项目状态筛选（可空，null=全部；0草稿 1报名中 2评审中 3已结束） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：逻辑删除标记
     *
     * @ignore
     */
    private Integer deleted;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;
}
