package com.kk.stumanager.modules.crisis.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 危机事件分页查询条件
 *
 * 供 GET /crisis/incident/page（列表）与 GET /crisis/stats（统计）共用，
 * 两者共用同一套筛选条件，保证列表与统计口径永远一致。
 *
 * 数据权限：collegeId / classIds 由 Service 按当前登录角色自动填充
 * （院长/书记本院、辅导员本班；其他角色含学生不可见），前端不传；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。
 */
@Data
public class CrisisIncidentQuery {

    /** 事件类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他；null=全部 */
    private Integer incidentType;

    /** 事件等级：1一般 2较大 3重大 4特别重大；null=全部 */
    private Integer incidentLevel;

    /** 状态：0待处置 1处置中 2已处置 3已复盘；null=全部 */
    private Integer status;

    /** 关键字模糊匹配：事件标题/事件编号/主责学生姓名；null=不限 */
    private String keyword;

    /** 发生时间起（含当天），格式 yyyy-MM-dd；null=不限 */
    private LocalDate dateFrom;

    /** 发生时间止（含当天全天），格式 yyyy-MM-dd；null=不限 */
    private LocalDate dateTo;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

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

    /** 页码，默认 1；小于 1 时按 1 处理 */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100；统计接口不使用 */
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
