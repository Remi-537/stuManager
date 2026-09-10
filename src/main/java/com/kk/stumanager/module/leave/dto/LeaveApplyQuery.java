package com.kk.stumanager.module.leave.dto;

import lombok.Data;

import java.util.List;

/**
 * 请假申请分页查询条件
 *
 * <p>对应接口：GET /leave/approve/page（请假审批列表分页，第 12 课：辅导员/书记/管理员按数据范围查看）。
 *
 * <p>本课知识点：
 * ① 查询条件 DTO 与实体分离（架构文档 9.3）：collegeId/classIds 是"范围条件"而非业务字段；
 * ② offset/deleted 是内部计算字段——用包装类型 Long 而非 long（空串可转 null 不报错，踩坑 #14.5）。
 */
@Data
public class LeaveApplyQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤；来源：stu_student.name LIKE %keyword%） */
    private String keyword;

    /** 请假状态筛选（可空，null=全部；0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 7已撤销；来源：leave_apply.status 精确匹配，字典取自 LeaveStatus 枚举；前端审批页默认传 1待辅导员审批） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    // ===== 前端筛选条件（与数据范围分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：学院筛选（可空，null=不限；来源：edu_class.college_id 精确匹配） */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：班级筛选（可空，null=不限；来源：stu_student.class_id 精确匹配） */
    private Long filterClassId;

    // ===== 以下为 Service 内部字段（数据权限范围条件，不由前端直接传） =====

    /** 内部字段：前端勿传，Service 内部填充——数据权限"学院范围"（dean/书记取登录人 sys_user.college_id；未配置归属学院时置 -1 使条件恒不匹配，绝不放行为全部；可空，null=不参与过滤） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"班级范围"（辅导员本班班级ID列表，用于 IN 查询；没带班时置 [-1] 保证空范围；可空，null=不参与过滤） */
    private List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——逻辑删除过滤，Service 恒置 0（来源：SQL l.deleted = 0） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize */
    private Long offset;
}
