package com.kk.stumanager.module.crisis.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 事件分页查询条件。
 * collegeId/classIds 是数据范围条件（Service 拼好再传）：
 * dean/secretary 本院 / counselor 本班 / 其他角色无权限（空范围 → 查不到）。
 */
@Data
public class CrisisIncidentQuery {

    /** 事件类型 */
    private Integer incidentType;

    /** 事件等级 */
    private Integer incidentLevel;

    /** 状态机 */
    private Integer status;

    /** 标题/编号/学生姓名模糊 */
    private String keyword;

    /** 发生时间起（含） */
    private LocalDate dateFrom;

    /** 发生时间止（含） */
    private LocalDate dateTo;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 学院范围 */
    private Long collegeId;

    /** 班级范围 */
    private List<Long> classIds;

    private Integer pageNum;
    private Integer pageSize;

    /** 偏移量（Service 计算） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;
}
