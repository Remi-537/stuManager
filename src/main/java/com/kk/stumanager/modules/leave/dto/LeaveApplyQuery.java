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

    /** 请假状态筛选（可空，0草稿 1审批中 3已批准 4已驳回 7已撤销） */
    private Integer status;

    /** 审批级别筛选（可空，1..N：只看停在第 N 级的单） */
    private Integer level;

    /**
     * 只看"该我批"的单（可空）：状态=审批中 且 本级角色包含我的角色（院长/管理员兜底可批）。
     *
     * 顶栏「请假待办」与审批页「待办」页签用它 —— 层级可配后"待我处理"不是固定的一级/二级。
     * 前端只传 true/false，Service 负责按配置翻译成级别集合。
     */
    private Boolean mine;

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

    /**
     * 内部字段（前端勿传，Service 填充）：只看这些级别（mine=true 时按角色翻译而来）
     *
     * @ignore
     */
    private List<Integer> currentLevels;
}
