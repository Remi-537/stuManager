package com.kk.stumanager.module.disc.dto;

import lombok.Data;

/**
 * 解除处分申请分页查询条件
 *
 * <p>对应接口：GET /disc/remove/page（解除申请列表分页，dean/书记本院、学生本人可见）。
 *
 * <p>本类只承载"筛选条件 + 数据权限范围条件"：keyword/status 来自前端，
 * userId/collegeId/offset 由 Service 按登录角色填充（查询条件 DTO 与实体分离，架构文档 9.3）。
 */
@Data
public class DiscRemoveQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤；来源：stu_student.name LIKE %keyword%） */
    private String keyword;

    /** 解除申请状态筛选（可空，null=全部；0待审批 1已批准 2已驳回；来源：disc_remove.status 精确匹配，字典取自 DiscRemoveStatus 枚举） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围（student 角色；值为学生档案ID，SQL 映射 disc_remove.student_id = #{userId}；查不到档案时置 -1；可空，null=不参与过滤） */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"学院范围"（dean/书记取登录人 sys_user.college_id；未配置归属学院时置 -1 使条件恒不匹配；可空，null=不参与过滤） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：学院筛选（可空，null=不限；来源：edu_class.college_id 精确匹配；XML 已支持，当前 DiscManage.vue 解除列表未传该参数） */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：班级筛选（可空，null=不限；来源：stu_student.class_id 精确匹配；XML 已支持，当前前端解除列表未传该参数） */
    private Long filterClassId;
}
