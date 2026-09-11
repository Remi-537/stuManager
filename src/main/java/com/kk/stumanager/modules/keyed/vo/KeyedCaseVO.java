package com.kk.stumanager.modules.keyed.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重点建档列表项响应模型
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
    private Long id;

    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    private String studentName;

    /** 学号；联表带出 */
    private String studentNo;

    /** 班级名称；联表带出 */
    private String className;

    /** 学院名称；联表带出 */
    private String collegeName;

    /** 关注类别：1心理关注 2学业困难 3经济困难 4行为异常 5家庭变故 6其他 */
    private Integer category;

    /** 类别文案：心理关注/学业困难/经济困难/行为异常/家庭变故/其他；未回填时为 null */
    private String categoryText;

    /** 关注等级：1一般 2重点 3紧急 */
    private Integer level;

    /** 等级文案：一般/重点/紧急；未回填时为 null */
    private String levelText;

    /** 建档原因 */
    private String reason;

    /** 状态：0在档 1已解除 */
    private Integer status;

    /** 状态文案：在档/已解除；未回填时为 null */
    private String statusText;

    /** 解除原因；未解除时为 null */
    private String resolveReason;

    /** 解除人姓名；联表带出，未解除时为 null */
    private String resolveByName;

    /** 解除时间；未解除时为 null */
    private LocalDateTime resolveTime;

    /** 建档人姓名；联表带出 */
    private String creatorName;

    /** 跟踪记录条数（子查询统计）；无记录时为 0 */
    private Integer recordCount;

    /** 创建时间（建档时间），格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}