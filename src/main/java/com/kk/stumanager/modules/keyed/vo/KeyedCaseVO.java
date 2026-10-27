package com.kk.stumanager.modules.keyed.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重点关注列表项响应模型
 *
 * 用于 GET /keyed/page 分页列表项。列表只带展示字段，不含跟踪记录（在详情接口返回）。
 *
 * 联表字段 studentName / studentNo / className / collegeName / creatorName 联表带出；
 * recordCount 由子查询统计带出；类别/等级/状态文案由 Service 翻译。
 * 数据范围：院长/书记本院、辅导员本班，学生及其他角色不可见。
 */
@Data
public class KeyedCaseVO {

    /** 档案主键 */
    /** 记录ID */
    private Long id;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    /** 学生姓名 */
    private String studentName;

    /** 学号；联表带出 */
    /** 学号 */
    private String studentNo;

    /** 班级名称；联表带出 */
    /** 班级名称 */
    private String className;

    /** 学院名称；联表带出 */
    /** 学院名称 */
    private String collegeName;

    /** 关注类别：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他 */
    /** 业务字段：category */
    private Integer category;

    /** 类别文案：心理健康/宗教信仰/身体疾病/学业困难/行为困难/经济困难/其他；未回填时为 null */
    /** 业务字段：categoryText */
    private String categoryText;

    /** 关注等级：1一般 2重点 3紧急 */
    /** 业务字段：level */
    private Integer level;

    /** 等级文案：一般/重点/紧急；未回填时为 null */
    /** 业务字段：levelText */
    private String levelText;

    /** 建档原因 */
    /** 失败原因 */
    private String reason;

    /** 状态：0在档 1已解除 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案：在档/已解除；未回填时为 null */
    /** 状态文案 */
    private String statusText;

    /** 解除原因；未解除时为 null */
    /** 业务字段：resolveReason */
    private String resolveReason;

    /** 解除人姓名；联表带出，未解除时为 null */
    /** 业务字段：resolveByName */
    private String resolveByName;

    /** 解除时间；未解除时为 null */
    /** 业务字段：resolveTime */
    private LocalDateTime resolveTime;

    /** 建档人姓名；联表带出 */
    /** 业务字段：creatorName */
    private String creatorName;

    /** 跟踪记录条数（子查询统计）；无记录时为 0 */
    /** 业务字段：recordCount */
    private Integer recordCount;

    /** 创建时间（建档时间），格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
