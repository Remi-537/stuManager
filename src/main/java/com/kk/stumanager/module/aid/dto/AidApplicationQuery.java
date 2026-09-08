package com.kk.stumanager.module.aid.dto;

import lombok.Data;

import java.util.List;

/**
 * 资助申请分页查询条件（与认定查询同结构，复用同一套内部范围字段约定）。
 */
@Data
public class AidApplicationQuery {

    /** 学生姓名模糊 */
    private String keyword;

    /** 项目筛选 */
    private Long fundItemId;

    /** 状态筛选（null=全部） */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 学生本人范围 */
    private Long userId;

    /** 学院范围 */
    private Long collegeId;

    /** 班级范围 */
    private List<Long> classIds;

    /** 偏移量（Service 计算） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;
}
