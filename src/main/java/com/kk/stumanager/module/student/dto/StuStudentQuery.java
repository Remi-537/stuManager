package com.kk.stumanager.module.student.dto;

import lombok.Data;

import java.util.List;

/**
 * 学生档案分页查询条件
 *
 * <p>供 GET /student/page 与 GET /student/export 使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。</p>
 *
 * <p>userId / classIds / collegeId 三个字段是「数据权限」的载体：前端不传，
 * 由 Service 层按当前登录角色自动填充（dean/书记本院 / 辅导员本班 / 学生本人）；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。</p>
 */
@Data
public class StuStudentQuery {

    /** 关键字：可空（null 或空串都不过滤）；对 stu_student.name / sys_user.user_no / sys_user.username 做 LIKE '%keyword%' 模糊匹配（三者任一命中即返回） */
    private String keyword;

    /** 所在班级 ID：可空（null=全部班级）；精确匹配 stu_student.class_id；与 filterClassId 效果等价（前端班级下拉实际传的是 filterClassId） */
    private Long classId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限「本院」：applyScope 对 dean/书记角色用当前登录人的 sys_user.college_id 覆盖；
     *  admin 角色直接 return（保留前端传入值），其他角色不设置。XML 条件 AND c.college_id = #{collegeId}。
     *  前端筛选请改用 filterCollegeId（前端 StudentManage.vue 的「所属学院」下拉已改为绑定 filterCollegeId） */
    private Long collegeId;

    /** 学籍状态：可空（null=全部）；取值范围 0在读 1休学 2退学 3毕业 4入伍保留学籍；精确匹配 stu_student.status（前端 StudentManage.vue 下拉用该字段） */
    private Integer status;

    /** 内部字段：前端勿传，Service 内部填充——数据权限「本人」：applyScope 对学生/学生管理员等其他角色设为当前登录用户 ID；
     *  XML 条件 AND s.user_id = #{userId}，即学生只能看到自己的档案 */
    private Long userId;

    /** 内部字段：前端勿传，Service 内部填充——数据权限「本班」：applyScope 对 counselor 角色设为
     *  edu_class.counselor_id = 当前用户 的班级 ID 列表，XML 用 IN 查询；列表为空时 page/export 直接返回空结果（防「空范围=全范围」） */
    private List<Long> classIds;

    /** 页码：可空，默认 1；取值范围 ≥1（为 null 或小于 1 时 Service 兜底为 1）；导出接口内部将其置 null（不分页） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100（为 null 或小于 1 时兜底为 10，大于 100 时收敛为 100，架构文档 9.2 防超大分页拖库）；导出接口内部将其置 null（不分页） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——page/export 一律 setDeleted(0)（只查未删除），传其他值会被覆盖；
     *  XML 条件 AND s.deleted = #{deleted}（为 null 时不过滤）。
     *  （待确认：本字段原注释称「回收站视图显式传 1」，但当前 Service 无条件覆盖为 0，学生模块未见回收站入口） */
    private Integer deleted;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（XML 中仅在 pageSize 非 null 时拼接 LIMIT）；导出时置 null */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）——所属学院筛选：可空（null=不过滤）；
     *  XML 条件 AND c.college_id = #{filterCollegeId}（按所关联班级的学院过滤，不是 stu_student 表字段）；学生未分班时不会被任何学院筛选命中 */
    private Long filterCollegeId;

    /** 前端筛选条件（不会被数据权限 applyScope 覆盖）——所在班级筛选：可空（null=不过滤）；
     *  XML 条件 AND s.class_id = #{filterClassId}；前端 StudentManage.vue 的「班级」下拉绑定此字段 */
    private Long filterClassId;
}
