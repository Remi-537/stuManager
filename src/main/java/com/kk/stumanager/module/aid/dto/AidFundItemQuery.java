package com.kk.stumanager.module.aid.dto;

import lombok.Data;

/**
 * 资助项目分页查询条件。
 * 内部计算字段 offset 用包装类型 Long（空串可绑 null 不报错，踩坑 #14.5）。
 */
@Data
public class AidFundItemQuery {

    /** 项目名称模糊 */
    private String keyword;

    /** 项目类型筛选（字典编码） */
    private String fundType;

    /** 状态筛选（null=全部） */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;

    /** 内部字段（Service 恒置 0） */
    private Integer deleted;

    /** 内部字段（Service 计算） */
    private Long offset;
}
