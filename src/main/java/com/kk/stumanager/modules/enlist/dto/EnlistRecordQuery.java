package com.kk.stumanager.modules.enlist.dto;

import lombok.Data;

import java.util.List;

/**
 * 应征登记分页查询条件
 *
 * 管理列表与"我的应征"共用（my 版本由 Service 填充 userId 内部字段按本人过滤）。
 *
 * 数据权限：collegeId / classIds 由 Service 按当前登录角色自动填充
 * （院长/书记本院、辅导员本班），前端不传；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。
 */
@Data
public class EnlistRecordQuery {

    /** 应征年份（yyyy）；null=全部 */
    /** 业务字段：applyYear */
    private String applyYear;

    /** 军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他；null=全部 */
    /** 业务字段：branch */
    private Integer branch;

    /** 入伍来源：1地方入伍 2学校入伍；null=全部 */
    /** 业务字段：source */
    private Integer source;

    /** 批次；null=全部 */
    /** 业务字段：batch */
    private String batch;

    /** 状态：0已登记 1初审通过 2终审通过 3已入伍 9已驳回；null=全部 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 关键字模糊匹配：学生姓名/学号；null=不限 */
    /** 业务字段：keyword */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限 / 本人范围条件） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围（登录账号ID，经学生档案 user_id 过滤）
     *
     * @ignore
     */
    /** 业务字段：userId */
    private Long userId;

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
