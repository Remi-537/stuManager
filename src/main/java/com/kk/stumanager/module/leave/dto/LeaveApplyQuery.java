package com.kk.stumanager.module.leave.dto;

import lombok.Data;

import java.util.List;

/**
 * 请假审批列表查询条件（第 12 课：辅导员/书记/管理员按数据范围查看）。
 *
 * 本课知识点：
 * ① 查询条件 DTO 与实体分离（架构文档 9.3）：collegeId/classIds 是"范围条件"而非业务字段；
 * ② offset/deleted 是内部计算字段——用包装类型 Long 而非 long（空串可转 null 不报错，踩坑 #14.5）。
 */
@Data
public class LeaveApplyQuery {

    /** 学生姓名模糊 */
    private String keyword;

    /** 状态机码筛选（1待辅导员 / 2待书记 / 其他；null=全部） */
    private Integer status;

    /** 页码（默认 1） */
    private Integer pageNum;

    /** 每页条数（默认 10，上限 100） */
    private Integer pageSize;

    // ===== 前端筛选条件（与数据范围分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选 */
    private Long filterCollegeId;

    /** 班级筛选 */
    private Long filterClassId;

    // ===== 以下为 Service 内部字段（数据权限范围条件，不由前端直接传） =====

    /** 学院范围（书记"本院"） */
    private Long collegeId;

    /** 班级范围（辅导员"本班"，IN 查询） */
    private List<Long> classIds;

    /** 逻辑删除过滤（Service 恒置 0） */
    private Integer deleted;

    /** 偏移量（Service 计算） */
    private Long offset;
}
