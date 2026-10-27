package com.kk.stumanager.modules.keyed.dto;

import lombok.Data;

import java.util.List;

/**
 * 重点关注分页查询条件
 *
 * 数据权限：collegeId / classIds 由 Service 按当前登录角色自动填充
 * （院长/书记本院、辅导员本班；学生等其他角色不可见），前端不传；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。
 */
@Data
public class KeyedCaseQuery {

    /** 关注类别：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他；null=全部 */
    /** 业务字段：category */
    private Integer category;

    /** 关注等级：1一般 2重点 3紧急；null=全部 */
    /** 业务字段：level */
    private Integer level;

    /** 状态：0在档 1已解除；null=全部 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 关键字模糊匹配：学生姓名/建档原因；null=不限 */
    /** 业务字段：keyword */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据范围
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据范围
     *
     * @ignore
     */
    /** 业务字段：classIds */
    private List<Long> classIds;

    /** 页码，默认 1；小于 1 时按 1 处理 */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被数据权限覆盖） =====

    /** 学院筛选；null=全部（不受数据权限影响） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选；null=全部（不受数据权限影响） */
    /** 业务字段：filterClassId */
    private Long filterClassId;
}
