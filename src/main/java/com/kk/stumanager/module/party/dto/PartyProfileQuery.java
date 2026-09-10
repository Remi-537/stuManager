package com.kk.stumanager.module.party.dto;

import lombok.Data;

import java.util.List;

/**
 * 党团档案分页查询条件
 *
 * <p>供 GET /party/profile/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。</p>
 *
 * <p>数据权限：userId / collegeId / classIds 三个字段是「数据权限」的载体，前端不传，
 * 由 Service 层按当前登录角色自动填充（dean/书记本院 / 辅导员本班 / 学生本人）；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。</p>
 *
 * <p>第 17 课知识点：分页条件的固定结构 = 业务筛选字段 + 分页字段 + Service 内部范围字段 +
 * 前端独立筛选字段；后两类分开命名是踩坑 #22（空范围 = 全范围）之后的整改结果。</p>
 */
@Data
public class PartyProfileQuery {

    /** 关键字：可空（空 = 不限）；模糊匹配学生姓名（stu_student.name LIKE）或教师姓名（sys_user.real_name LIKE）；数据来源：query 参数 keyword（前端关键字输入框） */
    private String keyword;

    /** 档案身份筛选：1党员 2预备党员 3团员（PartyProfileType 枚举）；可空（null = 全部）；精确匹配 party_profile.profile_type；数据来源：query 参数 profileType（前端身份下拉） */
    private Integer profileType;

    /** 人员类型筛选：1教师 2学生（第 29 课整改 18）；可空（null = 全部）；精确匹配 party_profile.person_type；数据来源：query 参数 personType（前端人员类型下拉） */
    private Integer personType;

    /** 页码：可空，默认 1；取值范围 ≥1（Service 兜底：null 或小于 1 一律置 1）；数据来源：query 参数 pageNum（前端分页组件） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1~100（Service 兜底：null 或小于 1 置 10，大于 100 收敛为 100）；数据来源：query 参数 pageSize（前端分页组件） */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围；仅「学生」角色被设置（XML 以 p.student_id = #{userId} 过滤），学生档案缺失时置 -1（恒不匹配）；非学生角色保持 null（不加此条件）；数据来源：Service applyScope 按登录角色填充 */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——dean/书记「本院」数据范围；XML 以 COALESCE(edu_class.college_id, sys_user.college_id) = #{collegeId} 过滤；登录人未配置归属学院时置 -1（绝不放行为「全部」，踩坑 #22）；数据来源：Service applyScope 按登录角色填充 */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——辅导员「本班」数据范围（XML 以 stu_student.class_id IN (...) 过滤）；辅导员未带班时置 [-1]（恒不匹配，长度为 1 而非空列表——空列表会让 XML 跳过整段过滤）；数据来源：Service applyScope 查辅导员带班班级后填充 */
    private List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（强转 long 防大页码溢出）；为 null 时 XML 不拼 LIMIT；数据来源：Service 分页兜底后计算 */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 COALESCE(edu_class.college_id, sys_user.college_id) = #{filterCollegeId} 过滤（学生按班级学院、教师按账号学院）；数据来源：query 参数 filterCollegeId（前端学院筛选下拉） */
    private Long filterCollegeId;

    /** 班级筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 stu_student.class_id = #{filterClassId} 过滤（教师档案无班级，故不会命中）；数据来源：query 参数 filterClassId（前端班级筛选下拉） */
    private Long filterClassId;
}
