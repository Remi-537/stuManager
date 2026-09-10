package com.kk.stumanager.modules.student.dto;

import lombok.Data;

import java.util.List;

/**
 * 学生档案分页查询条件
 *
 * 供 GET /student/page 与 GET /student/export 使用（@ModelAttribute 绑定，按字段展开为 query 参数）。
 *
 * userId / classIds / collegeId 为内部字段，前端无需传；前端做筛选请用 filterCollegeId / filterClassId。
 */
@Data
public class StuStudentQuery {

    /** 关键字：可空；按姓名/学号/账号模糊匹配 */
    private String keyword;

    /** 所在班级 ID：可空；与 filterClassId 等价，前端推荐用 filterClassId */
    private Long classId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据权限。
     *
     * @ignore
     */
    private Long collegeId;

    /** 学籍状态：可空；0在读 1休学 2退学 3毕业 4入伍保留学籍 */
    private Integer status;

    /**
     * 内部字段（前端勿传，Service 填充）：本人数据权限。
     *
     * @ignore
     */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据权限。
     *
     * @ignore
     */
    private List<Long> classIds;

    /** 页码：可空，默认 1；小于 1 时按 1 处理；导出接口不分页 */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1-100，超过 100 按 100 处理；导出接口不分页 */
    private Integer pageSize;

    /** 删除状态：可空；0正常 1已删除，当前接口仅返回未删除数据 */
    private Integer deleted;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量。
     *
     * @ignore
     */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被数据权限覆盖） =====

    /** 前端筛选条件——所属学院筛选：可空；学生未分班时不会被任何学院筛选命中 */
    private Long filterCollegeId;

    /** 前端筛选条件——所在班级筛选：可空；与 classId 效果等价 */
    private Long filterClassId;
}
