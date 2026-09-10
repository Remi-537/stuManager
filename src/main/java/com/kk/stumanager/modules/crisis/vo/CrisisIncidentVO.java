package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机事件列表项响应模型
 *
 * 用于 GET /crisis/incident/page 分页列表项。列表只带展示字段，不含事件描述全文（全文在详情接口返回）。
 *
 * 联表字段 studentName / className / collegeName / reporterName 联表带出；
 * actionCount 由子查询统计带出；类型/等级/状态文案由 Service 翻译。
 *
 * 上报即存，无草稿态：状态机纯线性 0待处置 → 1处置中 → 2已处置 → 3已复盘，无分支、无回退。
 * 数据范围：院长/书记本院、辅导员本班，学生及其他角色不可见。
 */
@Data
public class CrisisIncidentVO {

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

    /** 主责学生档案ID；无单一主责学生的事件为 null */
    private Long studentId;

    /** 主责学生姓名；联表带出，未关联时为 null */
    private String studentName;

    /** 班级名称；联表带出，未关联时为 null */
    private String className;

    /** 学院名称；联表带出，未关联时为 null */
    private String collegeName;

    /** 上报人用户ID */
    private Long reporterId;

    /** 上报人姓名；联表带出，未关联时为 null */
    private String reporterName;

    /** 上报时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime reportTime;

    /** 状态：0待处置 1处置中 2已处置 3已复盘（上报后固定从 0待处置 起） */
    private Integer status;

    /** 状态文案：待处置/处置中/已处置/已复盘；未回填时为 null */
    private String statusText;

    /** 处置结论（标记已处置时写入）；未处置时为 null */
    private String conclusion;

    /** 处置记录条数（子查询统计）；无记录时为 0 */
    private Integer actionCount;

    /** 创建时间（落库时间），格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
