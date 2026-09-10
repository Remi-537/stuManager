package com.kk.stumanager.module.aid.dto;

import lombok.Data;

import java.util.List;

/**
 * 困难认定分页查询条件
 *
 * <p>对应接口：GET /aid/difficulty/page（困难认定分页，dean/书记本院、辅导员本班、学生本人可见）。
 *
 * <p>userId/collegeId/classIds 是数据权限范围条件（Service 内部拼，不由前端直接传）；
 * 申请资助前的"是否已有进行中申请"复查也复用本类（只传 userId/pageNum/pageSize/offset）。
 */
@Data
public class AidDifficultyApplyQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤；来源：stu_student.name LIKE %keyword%） */
    private String keyword;

    /** 困难认定状态筛选（可空，null=全部；0待评议 1待学院审核 2已认定 3未通过；来源：aid_difficulty_apply.status 精确匹配，字典取自 AidDifficultyStatus 枚举） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1；Service 兜底：null 或 <1 一律收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100；Service 兜底：null 或 <1 收敛为 10，>100 收敛为 100） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围（student 角色；值为学生档案ID，SQL 映射 aid_difficulty_apply.student_id = #{userId} 而非登录账号ID；查不到档案时置 -1；可空，null=不参与过滤） */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"学院范围"（dean/书记取登录人 sys_user.college_id；未配置归属学院时置 -1 使条件恒不匹配；可空，null=不参与过滤） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限"班级范围"（辅导员本班班级ID列表，用于 IN 查询；没带班时置 [-1] 保证空范围；可空，null=不参与过滤） */
    private List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（复用本类做重复申请检查时必须显式置 0） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：学院筛选（可空，null=不限；来源：edu_class.college_id 精确匹配） */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）：班级筛选（可空，null=不限；来源：stu_student.class_id 精确匹配） */
    private Long filterClassId;
}
