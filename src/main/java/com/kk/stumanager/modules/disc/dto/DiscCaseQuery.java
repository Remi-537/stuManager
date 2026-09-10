package com.kk.stumanager.modules.disc.dto;

import lombok.Data;

/**
 * 违纪事件分页查询条件
 *
 * 对应接口：GET /disc/case/page。
 *
 * keyword/status/pageNum/pageSize 来自前端；userId/collegeId/classIds 为数据权限范围条件，由 Service 填充。
 */
@Data
public class DiscCaseQuery {

    /** 学生姓名模糊匹配（可空，不传不参与过滤） */
    private String keyword;

    /** 违纪事件状态筛选（可空，0待处理 1已处分，不传=全部） */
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
     * 内部字段（前端勿传，Service 填充）：班级范围
     *
     * @ignore
     */
    private java.util.List<Long> classIds;

    /**
     * 内部字段（前端勿传，Service 填充）：逻辑删除
     *
     * @ignore
     */
    private Integer deleted;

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
