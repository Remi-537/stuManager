package com.kk.stumanager.modules.disc.dto;

import lombok.Data;

/**
 * 解除处分申请分页查询条件
 *
 * 对应接口：GET /disc/remove/page。
 *
 * keyword/status/pageNum/pageSize 来自前端；userId/collegeId 为数据权限范围条件，由 Service 填充。
 */
@Data
public class DiscRemoveQuery {

    /** 学生姓名模糊匹配（可空，不传不参与过滤） */
    private String keyword;

    /** 解除申请状态筛选（可空，0待审批 1已批准 2已驳回，不传=全部） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件，前端勿传） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人
     *
     * @ignore
     */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：学院范围
     *
     * @ignore
     */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量
     *
     * @ignore
     */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名） =====

    /** 学院筛选（可空，null=不限） */
    private Long filterCollegeId;

    /** 班级筛选（可空，null=不限） */
    private Long filterClassId;
}
