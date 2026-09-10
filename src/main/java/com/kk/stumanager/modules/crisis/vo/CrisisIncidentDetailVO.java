package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 危机事件详情响应模型
 *
 * 用于 GET /crisis/incident/{id}：列表字段 + 完整描述 + 处置时间线 + 总结复盘。
 *
 * 事件主体字段联表带出；actions 由 Service 另查处置记录（按处置时间正序），
 * summary 由 Service 另查复盘记录。
 *
 * 列表接口只带展示字段（轻），详情接口才返回描述全文、时间线与总结（全），故拆成两个 VO。
 */
@Data
public class CrisisIncidentDetailVO {

    /** 事件主键 */
    private Long id;

    /** 事件编号（唯一），格式 CJ + yyyyMMdd + 3 位当日流水 */
    private String incidentNo;

    /** 事件类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他 */
    private Integer incidentType;

    /** 类型文案：人身安全/心理危机/舆情/公共卫生/自然灾害/其他；未回填时为 null */
    private String incidentTypeText;

    /** 事件等级：1一般 2较大 3重大 4特别重大；≥3 重大及以上即时通知书记/管理员 */
    private Integer incidentLevel;

    /** 等级文案：一般/较大/重大/特别重大；未回填时为 null */
    private String incidentLevelText;

    /** 事件标题 */
    private String title;

    /** 发生时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime occurTime;

    /** 发生地点；可空 */
    private String location;

    /** 事件描述全文，最长 2000 个字符；仅详情接口返回 */
    private String description;

    /** 主责学生档案ID；无单一主责学生时为 null */
    private Long studentId;

    /** 主责学生姓名；联表带出，未关联时为 null */
    private String studentName;

    /** 班级名称；联表带出，未关联时为 null */
    private String className;

    /** 学院名称；联表带出，未关联时为 null */
    private String collegeName;

    /** 涉及学生档案ID列表（英文逗号分隔，仅展示用）；可空 */
    private String involveStudentIds;

    /** 上报人用户ID */
    private Long reporterId;

    /** 上报人姓名；联表带出，未关联时为 null */
    private String reporterName;

    /** 上报时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime reportTime;

    /** 状态：0待处置 1处置中 2已处置 3已复盘 */
    private Integer status;

    /** 状态文案：待处置/处置中/已处置/已复盘；未回填时为 null */
    private String statusText;

    /** 处置结论（标记已处置时写入）；未处置时为 null */
    private String conclusion;

    /** 创建时间（落库时间），格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

    /** 处置时间线，元素为 CrisisActionVO；无处置记录时为空数组 */
    private List<CrisisActionVO> actions;

    /** 处置总结（复盘四段式 + 总结人/时间）；未复盘时为 null */
    private CrisisSummaryVO summary;
}
