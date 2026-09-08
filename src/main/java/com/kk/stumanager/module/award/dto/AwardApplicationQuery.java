package com.kk.stumanager.module.award.dto;

import lombok.Data;

import java.util.List;

/**
 * 申请分页查询条件。
 * userId/collegeId/classIds 是数据权限范围条件（Service 拼好再传）：
 * dean/secretary 本院 / counselor 本班 / student 本人。
 */
@Data
public class AwardApplicationQuery {

    /** 奖项ID（可选：不传则查全部奖项） */
    private Long itemId;

    /** 申请状态（可选） */
    private Integer status;

    /** 学生姓名模糊 */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 学生本人范围 */
    private Long userId;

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
