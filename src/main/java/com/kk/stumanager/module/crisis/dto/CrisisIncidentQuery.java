package com.kk.stumanager.module.crisis.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 危机事件分页查询条件
 *
 * <p>供 GET /crisis/incident/page（列表）与 GET /crisis/stats（统计）共用——
 * 两者在 XML 里共用同一个 scope 片段，保证「列表筛选条件」与「统计口径」永远一致
 * （改一处、五处生效，避免「加了个筛选条件忘了改统计」的经典事故）。</p>
 *
 * <p>数据权限：collegeId / classIds 是「数据权限」的载体，前端不传，由 Service 层按当前登录角色自动填充
 * （dean/secretary 本院 / counselor 本班 / 其他角色（含学生）置空范围 -1 → 查不到）；
 * 前端做筛选请用 filterCollegeId / filterClassId，避免被数据权限覆盖。</p>
 */
@Data
public class CrisisIncidentQuery {

    /** 事件类型筛选：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他（CrisisType 枚举）；可空（null = 全部）；精确匹配 crisis_incident.incident_type；数据来源：query 参数 incidentType（前端筛选条件） */
    private Integer incidentType;

    /** 事件等级筛选：1一般 2较大 3重大 4特别重大（CrisisLevel 枚举）；可空（null = 全部）；精确匹配 crisis_incident.incident_level；数据来源：query 参数 incidentLevel（前端筛选条件） */
    private Integer incidentLevel;

    /** 状态筛选：0待处置 1处置中 2已处置 3已复盘（CrisisStatus 枚举）；可空（null = 全部）；精确匹配 crisis_incident.status；数据来源：query 参数 status（前端筛选条件） */
    private Integer status;

    /** 关键字模糊：可空（空 = 不限）；XML 同时匹配事件标题（crisis_incident.title）、事件编号（incident_no）、主责学生姓名（stu_student.name）；数据来源：query 参数 keyword（前端关键字输入框） */
    private String keyword;

    /** 发生时间起（含当天）；格式 yyyy-MM-dd（LocalDate）；可空（null = 不限）；XML 以 occur_time ≥ #{dateFrom} 过滤；数据来源：query 参数 dateFrom（前端日期区间起始值） */
    private LocalDate dateFrom;

    /** 发生时间止（含当天）；格式 yyyy-MM-dd（LocalDate）；可空（null = 不限）；XML 以 occur_time < dateTo + 1 天 过滤（含当天全天，故 SQL 侧用 DATE_ADD 加一天再比）；数据来源：query 参数 dateTo（前端日期区间结束值） */
    private LocalDate dateTo;

    // ===== 以下为 Service 内部字段（数据权限范围条件） =====

    /** 内部字段：前端勿传，Service 内部填充——dean/书记「本院」数据范围（XML 以 crisis_incident.college_id = #{collegeId} 过滤）；登录人未配置归属学院时置 -1；无权限角色（含学生）置 -1（恒不匹配，绝不放行为「全部」）；数据来源：Service applyScope 按登录角色填充（dean/书记本院范围） */
    private Long collegeId;

    /** 内部字段：前端勿传，Service 内部填充——辅导员「本班」数据范围（XML 以 crisis_incident.class_id IN (...) 过滤）；辅导员未带班时置 [-1]；无权限角色（含学生）置 [-1]（恒不匹配，长度为 1 而非空列表——空列表会让 XML 跳过整段过滤，踩坑 #28）；数据来源：Service applyScope 查辅导员带班班级后填充（本班范围） */
    private List<Long> classIds;

    /** 页码：可空，默认 1；取值范围 ≥1（Service 兜底：null 或 <1 一律置 1）；数据来源：query 参数 pageNum（前端分页组件） */
    private Integer pageNum;

    /** 每页条数：可空，默认 10；取值范围 1~100（Service 兜底：null 或 <1 置 10，>100 收敛为 100）；统计接口不使用该字段；数据来源：query 参数 pageSize（前端分页组件） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize（强转 long 防大页码溢出）；为 null 时 XML 不拼 LIMIT（统计接口不设该值）；数据来源：Service 分页兜底后计算（(pageNum-1)*pageSize） */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名，避免被 applyScope 覆盖） =====

    /** 学院筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 crisis_incident.college_id = #{filterCollegeId} 过滤；数据来源：query 参数 filterCollegeId（前端学院筛选下拉） */
    private Long filterCollegeId;

    /** 班级筛选：可空（null = 全部）；前端筛选条件（不会被数据权限 applyScope 覆盖）；XML 以 crisis_incident.class_id = #{filterClassId} 过滤；数据来源：query 参数 filterClassId（前端班级筛选下拉） */
    private Long filterClassId;
}
