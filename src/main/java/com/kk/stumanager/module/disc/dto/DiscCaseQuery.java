package com.kk.stumanager.module.disc.dto;

import lombok.Data;

/**
 * 违纪事件分页查询条件。
 *
 * 【知识点①】查询条件 DTO 与实体分离（架构文档 9.3，本模块再落地）：
 *   keyword 是"搜索词"不是表字段；userId/collegeId/classIds 是"数据权限范围条件"不是业务字段——
 *   这些都不属于实体，单独一个 Query 类承载，避免实体被查询逻辑污染。
 *
 * 【知识点②】内部字段用包装类型（踩坑 #14.5 的教训）：
 *   offset 用 Long 而不是 long——前端误传空串时能绑成 null 而不是直接 400；
 *   内部计算字段一律"包装类型 + Service 兜底"。
 */
@Data
public class DiscCaseQuery {

    /** 学生姓名模糊 */
    private String keyword;

    /** 事件状态筛选（0待处理 1已处分；null=全部） */
    private Integer status;

    /** 页码（默认 1） */
    private Integer pageNum;

    /** 每页条数（默认 10，上限 100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件，不由前端直接传）=====

    /** 学生本人范围（student 角色：只能查自己的事件） */
    private Long userId;

    /** 学院范围（secretary 角色：本院） */
    private Long collegeId;

    /** 班级范围（counselor 角色：本班） */
    private java.util.List<Long> classIds;

    /** 逻辑删除过滤（Service 恒置 0） */
    private Integer deleted;

    /** 偏移量（Service 计算） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;
}
