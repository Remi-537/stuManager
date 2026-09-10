package com.kk.stumanager.module.aid.dto;

import lombok.Data;

import java.util.List;

/**
 * 资助申请分页查询条件
 *
 * <p>对应接口：GET /aid/apply/page（资助申请分页，dean/书记本院、辅导员本班、学生本人可见）。
 *
 * <p>与困难认定查询同结构，复用同一套内部范围字段约定（userId/collegeId/classIds/offset）。
 */
@Data
public class AidApplicationQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤；来源：stu_student.name LIKE %keyword%） */
    private String keyword;

    /** 资助项目筛选（可空，null=不限，取值 ≥1；来源：aid_application.fund_item_id 精确匹配） */
    private Long fundItemId;

    /** 资助申请状态筛选（可空，null=全部；0待评议 1待学院审核 2待学校审定 3已通过 4未通过；来源：aid_application.status 精确匹配，字典取自 AidApplicationStatus 枚举） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围（student 角色；值为学生档案ID，SQL 映射 aid_application.student_id = #{userId} 而非登录账号ID；查不到档案时置 -1；可空，null=不参与过滤） */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"学院范围"（dean/书记取登录人 sys_user.college_id；未配置归属学院时置 -1 使条件恒不匹配；可空，null=不参与过滤） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"班级范围"（辅导员本班班级ID列表，用于 IN 查询；没带班时置 [-1] 保证空范围；可空，null=不参与过滤） */
    private List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：学院筛选（可空，null=不限；来源：edu_class.college_id 精确匹配） */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：班级筛选（可空，null=不限；来源：stu_student.class_id 精确匹配） */
    private Long filterClassId;
}
