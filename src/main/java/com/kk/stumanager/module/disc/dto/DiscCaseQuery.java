package com.kk.stumanager.module.disc.dto;

import lombok.Data;

/**
 * 违纪事件分页查询条件
 *
 * <p>对应接口：GET /disc/case/page（违纪事件分页，dean/书记本院、辅导员本班、学生本人可见）。
 *
 * <p>【知识点①】查询条件 DTO 与实体分离（架构文档 9.3，本模块再落地）：
 *   keyword 是"搜索词"不是表字段；userId/collegeId/classIds 是"数据权限范围条件"不是业务字段——
 *   这些都不属于实体，单独一个 Query 类承载，避免实体被查询逻辑污染。
 *
 * <p>【知识点②】内部字段用包装类型（踩坑 #14.5 的教训）：
 *   offset 用 Long 而不是 long——前端误传空串时能绑成 null 而不是直接 400；
 *   内部计算字段一律"包装类型 + Service 兜底"。
 */
@Data
public class DiscCaseQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤；来源：stu_student.name LIKE %keyword%） */
    private String keyword;

    /** 违纪事件状态筛选（可空，null=全部；0待处理 1已处分；来源：disc_case.status 精确匹配） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件，不由前端直接传）=====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围（student 角色：只能查自己的事件；值为学生档案ID，SQL 映射 disc_case.student_id = #{userId} 而非登录账号ID；查不到档案时置 -1；可空，null=不参与过滤） */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"学院范围"（dean/书记取登录人 sys_user.college_id；未配置归属学院时置 -1 使条件恒不匹配；可空，null=不参与过滤） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"班级范围"（辅导员本班班级ID列表，用于 IN 查询；没带班时置 [-1] 保证空范围；可空，null=不参与过滤） */
    private java.util.List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——逻辑删除过滤，Service 恒置 0（来源：SQL c.deleted = 0） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：学院筛选（可空，null=不限；来源：edu_class.college_id 精确匹配） */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：班级筛选（可空，null=不限；来源：stu_student.class_id 精确匹配） */
    private Long filterClassId;
}
