package com.kk.stumanager.module.award.dto;

import lombok.Data;

import java.util.List;

/**
 * 获奖结果分页查询条件。
 * userId/collegeId/classIds 是数据权限范围条件（Service 拼好再传）：
 * dean/secretary 本院 / counselor 本班 / student 本人（且仅公示中的可见）。
 */
@Data
public class AwardResultQuery {

    /** 奖项ID（可选：不传则查全部） */
    private Long itemId;

    /** 结果状态：0待公示 1公示中 2已生效（可选） */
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

    /** 学生可见性过滤：true = 只查已公示以上（学生本人视图） */
    private Boolean publicizedOnly;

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
