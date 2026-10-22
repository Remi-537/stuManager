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
    /** 业务字段：keyword */
    private String keyword;

    /** 请假状态筛选（可空，0草稿 1审批中 3已批准 4已驳回 7已撤销） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 审批级别筛选（可空，1..N：只看停在第 N 级的单） */
    /** 业务字段：level */
    private Integer level;

    /**
     * 只看当前用户可审批的申请。
     *
     * 可空；Service 按当前流程配置与角色判断可审批级别。
     */
    /** 业务字段：mine */
    private Boolean mine;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    // ===== 前端筛选条件（与数据范围字段分开命名） =====

    /** 学院筛选（可空，null=不限） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选（可空，null=不限） */
    /** 业务字段：filterClassId */
    private Long filterClassId;

    // ===== 以下为 Service 内部字段（数据权限范围条件，前端勿传） =====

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
    private List<Long> classIds;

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

    /**
     * 内部字段（前端勿传，Service 填充）：只看这些级别（mine=true 时按角色翻译而来）
     *
     * @ignore
     */
    /** 业务字段：currentLevels */
    private List<Integer> currentLevels;
}
