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
    /** 业务字段：keyword */
    private String keyword;

    /** 违纪事件状态筛选（可空，0待处理 1已处分 2已处理无处分，不传=全部） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件，前端勿传） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人
     *
     * @ignore
     */
    /** 业务字段：userId */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：学院范围
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：班级范围
     *
     * @ignore
     */
    /** 业务字段：classIds */
    private java.util.List<Long> classIds;

    /**
     * 内部字段（前端勿传，Service 填充）：逻辑删除
     *
     * @ignore
     */
    /** 业务字段：deleted */
    private Integer deleted;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名） =====

    /** 学院筛选（可空，null=不限） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选（可空，null=不限） */
    /** 业务字段：filterClassId */
    private Long filterClassId;
}
