package com.kk.stumanager.modules.leave.dto;

import lombok.Data;

import java.util.List;

/**
 * 请假申请分页查询条件
 *
 * 对应接口：GET /leave/approve/page。
 *
 * keyword/status/pageNum/pageSize 来自前端；collegeId/classIds 为数据权限范围条件，由 Service 填充。
 */
@Data
public class LeaveApplyQuery {

    /** 学生姓名模糊匹配（可空，不传不参与过滤） */
    private String keyword;

    /** 请假状态筛选（可空，0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 7已撤销） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    // ===== 前端筛选条件（与数据范围字段分开命名） =====

    /** 学院筛选（可空，null=不限） */
    private Long filterCollegeId;

    /** 班级筛选（可空，null=不限） */
    private Long filterClassId;

    // ===== 以下为 Service 内部字段（数据权限范围条件，前端勿传） =====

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
    private List<Long> classIds;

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
}
