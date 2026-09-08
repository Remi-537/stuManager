package com.kk.stumanager.module.party.dto;

// ============================================================
// 第 17 课 · 档案分页查询条件
// 【知识点】userId/collegeId/classIds 是数据权限范围条件（Service 拼，不由前端传）。
// ============================================================
import lombok.Data;

import java.util.List;

@Data
public class PartyProfileQuery {

    // 学生姓名模糊
    private String keyword;

    // 档案身份筛选（null=全部）
    private Integer profileType;

    // 人员类型筛选：1教师 2学生（null=全部；第 29 课整改 18）
    private Integer personType;

    // 分页
    private Integer pageNum;
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    // 学生本人范围
    private Long userId;

    // 学院范围
    private Long collegeId;

    // 班级范围
    private List<Long> classIds;

    // 偏移量（Service 计算）
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;
}
