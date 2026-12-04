package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

import java.util.List;

/**
 * 实时综测成绩查询条件。
 *
 * 供 GET /assess/score/page 使用（@ModelAttribute 绑定）。
 * 前端筛选请用 filterCollegeId / filterClassId；collegeId / classIds / userId 由 Service 按登录角色填充。
 */
@Data
public class AssessScoreQuery {

    /** 学生姓名或学号模糊（可空） */
    private String keyword;

    /** 学年（可空 = 当前学年；all = 全部学年；如 2026-2027） */
    private String academicYear;

    /** 学院筛选（可空，空 = 全部） */
    private Long filterCollegeId;

    /** 班级筛选（可空，空 = 全部） */
    private Long filterClassId;

    /** 页码（可空，默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，上限 100） */
    private Integer pageSize;

    /** 数据范围内部字段：学生本人 */
    private Long userId;

    /** 数据范围内部字段：院长/书记本院 */
    private Long collegeId;

    /** 数据范围内部字段：辅导员负责班级或授权录入人的所属班级 */
    private List<Long> classIds;
}
