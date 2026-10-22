package com.kk.stumanager.modules.party.dto;

import lombok.Data;

import java.util.List;

/**
 * 党团档案分页查询条件
 *
 * 供 GET /party/profile/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。
 *
 * 内部字段由 Service 按登录角色自动填充：院长/书记本院、辅导员本班、学生本人；
 * 前端筛选请用 filterCollegeId / filterClassId，避免被数据范围覆盖。
 */
@Data
public class PartyProfileQuery {

    /** 关键字（可空，空 = 不限）：模糊匹配学生或教师姓名 */
    /** 业务字段：keyword */
    private String keyword;

    /** 档案类型：1入党流程 3团员（可空，空 = 全部；党员管理页传 1、团员管理页传 3） */
    /** 业务字段：profileType */
    private Integer profileType;

    /** 人员类型：1教师 2学生（可空，空 = 全部） */
    /** 业务字段：personType */
    private Integer personType;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围，档案缺失时置 -1
     *
     * @ignore
     */
    /** 业务字段：userId */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：院长/书记本院范围，缺学院归属时置 -1
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：辅导员本班范围，未带班时置 [-1]
     *
     * @ignore
     */
    /** 业务字段：classIds */
    private List<Long> classIds;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被覆盖） =====

    /** 学院筛选（可空，空 = 全部）；学生按班级学院、教师按账号学院 */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选（可空，空 = 全部） */
    /** 业务字段：filterClassId */
    private Long filterClassId;

    /** 党支部筛选（可空，空 = 全部）；按 party_profile.branch_name 精确匹配 */
    /** 业务字段：branchName */
    private String branchName;

    // ===== 前端流程筛选（第 49 课，前端写死参数名） =====

    /** 当前阶段筛选：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正 6正式党员（可空，空 = 全部） */
    /** 业务字段：currentStage */
    private Integer currentStage;

    /** 阶段状态筛选：0进行中 1已提交待审 2已通过已推进（可空，空 = 停留中(0/1)全部；与 currentStage 组合定位流程行） */
    /** 业务字段：currentStageStatus */
    private Integer currentStageStatus;
}
