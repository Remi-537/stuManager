package com.kk.stumanager.modules.award.dto;

import lombok.Data;

import java.util.List;

/**
 * 获奖结果分页查询条件
 *
 * 供 GET /award/result/page（分页列表 / 公示名单）使用（@ModelAttribute 绑定，框架按字段展开为 query 参数）。
 *
 * 数据权限：userId / collegeId / classIds / publicizedOnly 由 Service 按当前登录角色自动填充
 * （院长/书记本院、辅导员本班、学生本人且仅公示中的可见），前端不传；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。
 *
 * 结果状态机纯线性：待公示(0) → 公示中(1) → 已生效(2)；学生视图只返回已公示及之后的行。
 */
@Data
public class AwardResultQuery {

    /** 奖项ID筛选；不传则查全部奖项 */
    private Long itemId;

    /** 状态：0待公示 1公示中 2已生效；null=全部 */
    private Integer status;

    /** 学生姓名模糊匹配；null=不限 */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围
     *
     * @ignore
     */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据范围
     *
     * @ignore
     */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据范围
     *
     * @ignore
     */
    private List<Long> classIds;

    /**
     * 内部字段（前端勿传，Service 填充）：学生仅见已公示
     *
     * @ignore
     */
    private Boolean publicizedOnly;

    /** 页码，默认 1；小于 1 时按 1 处理 */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被数据权限覆盖） =====

    /** 学院筛选；null=全部（不受数据权限影响） */
    private Long filterCollegeId;

    /** 班级筛选；null=全部（不受数据权限影响） */
    private Long filterClassId;
}
