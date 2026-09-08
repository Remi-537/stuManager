package com.kk.stumanager.module.student.dto;

import lombok.Data;

import java.util.List;

/**
 * 学生分页查询条件（手写 SQL 风格）。
 *
 * 第 9 课新知识点：userId / classIds / collegeId 三个字段是「数据权限」的载体——
 * 前端不传，由 Service 层按当前登录角色自动填充（dean/书记本院 / 辅导员本班 / 学生本人）。
 */
@Data
public class StuStudentQuery {

    /** 关键字：姓名 / 学号(user_no) / 账号(username) 模糊匹配（可空） */
    private String keyword;

    /** 所在班级 ID（可空 = 全部班级） */
    private Long classId;

    /** 所在学院 ID（可空 = 全部学院；书记「本院」数据权限用） */
    private Long collegeId;

    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍（可空） */
    private Integer status;

    /** 数据权限：本人（学生角色看自己，Service 自动填充） */
    private Long userId;

    /** 数据权限：本班（辅导员角色，IN 查询，Service 自动填充） */
    private List<Long> classIds;

    /** 页码（可空，Service 默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10） */
    private Integer pageSize;

    /** 删除状态：0正常 1已删除（可空，Service 默认 0） */
    private Integer deleted;

    /** 内部计算字段：LIMIT 偏移量（包装类型） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;
}
