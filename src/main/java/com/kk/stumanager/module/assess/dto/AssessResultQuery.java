package com.kk.stumanager.module.assess.dto;

import lombok.Data;

import java.util.List;

/**
 * 测评结果分页查询条件
 *
 * <p>供 GET /assess/result/page 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。</p>
 *
 * <p>数据权限：userId / collegeId / classIds / publishedOnly 是「数据权限」的载体，前端不传，
 * 由 Service 层按当前登录角色自动填充（dean/secretary 本院 / counselor 本班 / student（含 student_admin）本人，且仅已发布以上可见）；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。</p>
 *
 * <p>第 23 课知识点：数据权限的完整含义 = 行级（范围）+ 值级（状态）双层过滤——
 * 同一张表对学生只暴露 status ≥ 1 的定稿行（草稿外露会造成焦虑/误读）。</p>
 */
@Data
public class AssessResultQuery {

    /** 方案ID（→assess_scheme.id，必传维度：结果依附方案）；由前端选择方案后传入；为 null 时不加该条件（查全部方案的结果）；数据来源：query 参数 schemeId（前端筛选条件） */
    private Long schemeId;

    /** 学生姓名模糊：可空（空 = 不限）；XML 以 stu_student.name LIKE '%关键字%' 匹配；数据来源：query 参数 keyword（前端关键字输入框） */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /** 内部字段：前端勿传，Service 内部填充——学生本人数据范围；仅「学生（含 student_admin）」角色被设置（XML 以 assess_result.student_id = #{userId} 过滤），学生档案缺失时置 -1（恒不匹配）；非学生角色保持 null（不加此条件）；数据来源：Service applyScope 按登录角色填充（学生本人范围） */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——dean/书记「本院」数据范围；XML 以 edu_class.college_id = #{collegeId} 过滤；登录人未配置归属学院时置 -1（绝不放行为「全部」，踩坑 #22）；数据来源：Service applyScope 按登录角色填充（dean/书记本院范围） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——辅导员「本班」数据范围（XML 以 stu_student.class_id IN (...) 过滤）；辅导员未带班时置 [-1]（恒不匹配，长度为 1 而非空列表——空列表会让 XML 跳过整段过滤）；数据来源：Service applyScope 查辅导员带班班级后填充（本班范围） */
    private List<Long> classIds;

    /** 内部字段：前端勿传，Service 内部填充——学生可见性过滤：true = 只查已发布以上（学生本人视图，XML 以 r.status ≥ 1 过滤）；仅学生角色被置 true，其余角色保持 null（不加此条件）；数据来源：Service applyScope 按登录角色填充（学生视图置 true） */
    private Boolean publishedOnly;

    /** 页码：可空，默认 1；取值范围 ≥1（Service 兜底：null 或 <1 一律置 1）；数据来源：query 参数 pageNum（前端分页组件） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1~100（Service 兜底：null 或 <1 置 10，>100 收敛为 100）；数据来源：query 参数 pageSize（前端分页组件） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（强转 long 防大页码溢出）；为 null 时 XML 不拼 LIMIT；数据来源：Service 分页兜底后计算（(pageNum-1)*pageSize） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 edu_class.college_id = #{filterCollegeId} 过滤；数据来源：query 参数 filterCollegeId（前端学院筛选下拉） */
    private Long filterCollegeId;

    /** 班级筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 stu_student.class_id = #{filterClassId} 过滤；数据来源：query 参数 filterClassId（前端班级筛选下拉） */
    private Long filterClassId;
}
