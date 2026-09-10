package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机事件列表项响应模型
 *
 * <p>用于 GET /crisis/incident/page 分页列表项。列表要「轻」：只带展示字段，
 * 不含事件描述全文（描述全文在详情接口 CrisisIncidentDetailVO 返回）。</p>
 *
 * <p>联表字段 studentName / className / collegeName / reporterName 由 XML LEFT JOIN 带出；
 * actionCount 由 XML 相关子查询带出（处置记录条数，一眼看出处置进度）；
 * 文案（incidentTypeText / incidentLevelText / statusText）由 Service 翻译。</p>
 *
 * <p>第 26 课知识点：危机事件上报即存（没有草稿态），状态机纯线性四步
 * 待处置(0) → 处置中(1) → 已处置(2) → 已复盘(3)，无分支、无回退；
 * 数据范围：dean/书记本院、辅导员本班，学生及其他角色完全不可见。</p>
 */
@Data
public class CrisisIncidentVO {

    /** 事件主键；数据来源：crisis_incident.id；非空 */
    private Long id;

    /** 事件编号（对外展示的业务编号，唯一），格式 CJ + yyyyMMdd + 3 位当日流水，如「CJ20260908001」；数据来源：crisis_incident.incident_no；非空 */
    private String incidentNo;

    /** 事件类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他（CrisisType 枚举）；数据来源：crisis_incident.incident_type；非空 */
    private Integer incidentType;

    /** 类型文案（人身安全/心理危机/舆情/公共卫生/自然灾害/其他）；数据来源：Service 用 CrisisType.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String incidentTypeText;

    /** 事件等级：1一般 2较大 3重大 4特别重大（CrisisLevel 枚举，≥3 重大及以上会上报时即时通知书记/管理员）；数据来源：crisis_incident.incident_level；非空 */
    private Integer incidentLevel;

    /** 等级文案（一般/较大/重大/特别重大）；数据来源：Service 用 CrisisLevel.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String incidentLevelText;

    /** 事件标题；数据来源：crisis_incident.title；非空 */
    private String title;

    /** 发生时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.occur_time；非空 */
    private LocalDateTime occurTime;

    /** 发生地点；数据来源：crisis_incident.location；可空 */
    private String location;

    /** 主责学生档案ID（→stu_student.id）；数据来源：crisis_incident.student_id；可空（如公共卫生/自然灾害等无单一主责学生的事件为 null） */
    private Long studentId;

    /** 主责学生姓名；数据来源：XML LEFT JOIN stu_student.name；无主责学生或档案缺失时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经冗余列 class_id）；可空（事件未关联班级时为 null） */
    private String className;

    /** 学院名称；数据来源：XML LEFT JOIN edu_college.college_name（经冗余列 college_id）；可空（事件未关联学院时为 null） */
    private String collegeName;

    /** 上报人用户ID（→sys_user.id）；数据来源：crisis_incident.reporter_id；非空 */
    private Long reporterId;

    /** 上报人姓名；数据来源：XML LEFT JOIN sys_user.real_name；上报账号缺失时为 null */
    private String reporterName;

    /** 上报时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.report_time；非空 */
    private LocalDateTime reportTime;

    /** 状态机：0待处置 1处置中 2已处置 3已复盘（CrisisStatus 枚举）；数据来源：crisis_incident.status；非空（上报即存，固定从 0待处置 起） */
    private Integer status;

    /** 状态文案（待处置/处置中/已处置/已复盘）；数据来源：Service 用 CrisisStatus.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 处置结论（标记已处置时与状态一起写入）；数据来源：crisis_incident.conclusion；可空（未处置时为 null） */
    private String conclusion;

    /** 处置记录条数（相关子查询）；数据来源：COUNT(crisis_action WHERE incident_id = i.id)；非空（无记录时为 0） */
    private Integer actionCount;

    /** 创建时间（落库时间）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.create_time；非空 */
    private LocalDateTime createTime;
}
