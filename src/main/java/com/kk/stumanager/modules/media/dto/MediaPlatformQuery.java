package com.kk.stumanager.modules.media.dto;

import lombok.Data;

/**
 * 平台字典分页查询（第 48 课）。
 */
@Data
public class MediaPlatformQuery {

    /** 名称关键字（可空，模糊） */
    /** 姓名 */
    private String name;

    /** 状态筛选（可空：1启用 0停用；null=全部） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空默认 1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空默认 10，上限 100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /** @ignore 内部字段：Service 写入的分页偏移，前端勿传 */
    /** 业务字段：offset */
    private Long offset;
}
