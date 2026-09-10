package com.kk.stumanager.module.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 危机事件详情响应模型
 *
 * <p>用于 GET /crisis/incident/{id}：列表字段 + 完整描述 + 处置时间线 + 总结复盘。</p>
 *
 * <p>事件主体由 XML LEFT JOIN stu_student、edu_class、edu_college、sys_user 带出；
 * actions 由 Service 另查 crisis_action（按 action_time 正序），summary 由 Service 另查 crisis_summary。</p>
 *
 * <p>第 26 课知识点「详情接口为什么单独建 VO」：列表要「轻」（只带展示字段），详情要「全」
 * （描述全文 + 时间线 + 总结）。用一个 VO 硬凑会出现「列表接口也返回 2000 字描述」的浪费，
 * 所以宁可两个 VO：CrisisIncidentVO（列表）+ CrisisIncidentDetailVO（详情）。</p>
 */
@Data
public class CrisisIncidentDetailVO {

    /** 事件主键；数据来源：crisis_incident.id；非空 */
    private Long id;

    /** 事件编号（对外展示的业务编号，唯一），格式 CJ + yyyyMMdd + 3 位当日流水；数据来源：crisis_incident.incident_no；非空 */
    private String incidentNo;

    /** 事件类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他（CrisisType 枚举）；数据来源：crisis_incident.incident_type；非空 */
    private Integer incidentType;

    /** 类型文案（人身安全/心理危机/舆情/公共卫生/自然灾害/其他）；数据来源：Service 用 CrisisType.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String incidentTypeText;

    /** 事件等级：1一般 2较大 3重大 4特别重大（CrisisLevel 枚举，≥3 重大及以上上报时即时通知书记/管理员）；数据来源：crisis_incident.incident_level；非空 */
    private Integer incidentLevel;

    /** 等级文案（一般/较大/重大/特别重大）；数据来源：Service 用 CrisisLevel.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String incidentLevelText;

    /** 事件标题；数据来源：crisis_incident.title；非空 */
    private String title;

    /** 发生时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.occur_time；非空 */
    private LocalDateTime occurTime;

    /** 发生地点；数据来源：crisis_incident.location；可空 */
    private String location;

    /** 事件描述全文（上报必填）；长度上限 2000 字符；数据来源：crisis_incident.description；非空（仅详情接口返回，列表接口不含） */
    private String description;

    /** 主责学生档案ID（→stu_student.id）；数据来源：crisis_incident.student_id；可空（无单一主责学生的事件为 null） */
    private Long studentId;

    /** 主责学生姓名；数据来源：XML LEFT JOIN stu_student.name；无主责学生或档案缺失时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经冗余列 class_id）；可空 */
    private String className;

    /** 学院名称；数据来源：XML LEFT JOIN edu_college.college_name（经冗余列 college_id）；可空 */
    private String collegeName;

    /** 涉及学生ID列表（逗号分隔的 stu_student.id 字符串，仅展示用，不做联表翻译）；数据来源：crisis_incident.involve_student_ids；可空 */
    private String involveStudentIds;

    /** 上报人用户ID（→sys_user.id）；数据来源：crisis_incident.reporter_id；非空 */
    private Long reporterId;

    /** 上报人姓名；数据来源：XML LEFT JOIN sys_user.real_name；上报账号缺失时为 null */
    private String reporterName;

    /** 上报时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.report_time；非空 */
    private LocalDateTime reportTime;

    /** 状态机：0待处置 1处置中 2已处置 3已复盘（CrisisStatus 枚举）；数据来源：crisis_incident.status；非空 */
    private Integer status;

    /** 状态文案（待处置/处置中/已处置/已复盘）；数据来源：Service 用 CrisisStatus.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 处置结论（标记已处置时与状态一起写入）；数据来源：crisis_incident.conclusion；可空（未处置时为 null） */
    private String conclusion;

    /** 创建时间（落库时间）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：crisis_incident.create_time；非空 */
    private LocalDateTime createTime;

    /** 处置时间线；元素类型 CrisisActionVO（id/incidentId/actionTime/measure/executorId/executorName/effect/createTime）；数据来源：Service 另查 crisis_action 按 action_time ASC, id ASC；无处置记录时为空数组（MyBatis 返回空 List，非 null） */
    private List<CrisisActionVO> actions;

    /** 处置总结（复盘四段式 + 总结人/时间）；元素类型 CrisisSummaryVO（一对一，uk_incident 唯一键）；数据来源：Service 另查 crisis_summary；未复盘时为 null */
    private CrisisSummaryVO summary;
}
