package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评结果响应模型
 *
 * 用于 GET /assess/result/page 分页列表项（学生本人视图只返回已发布的定稿行）。
 *
 * 姓名/班级由联表带出，未关联时为 null；状态文案由 Service 用枚举翻译。
 * 总分与排名由计算任务（PUT /assess/scheme/{id}/calculate）生成并落库快照。
 *
 * 结果状态机为方案级批量推进：草稿(0) → 已发布(1) → 已公示(2)。
 */
@Data
public class AssessResultVO {

    /** 结果ID */
    /** 记录ID */
    private Long id;

    /** 方案ID */
    /** 业务字段：schemeId */
    private Long schemeId;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出，未关联时为 null */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称；联表带出，学生未分班时为 null */
    /** 班级名称 */
    private String className;

    /** 总分（加权求和，计算时快照）；口径 = Σ(三类评分算术平均 × 权重/100)，保留 2 位小数 */
    /** 业务字段：totalScore */
    private BigDecimal totalScore;

    /** 班级排名（同分并列，如 1,1,3）；学生缺班级归属时为 null */
    /** 业务字段：classRank */
    private Integer classRank;

    /** 学院排名（同分并列，如 1,1,3）；班级未归属学院时为 null */
    /** 业务字段：collegeRank */
    private Integer collegeRank;

    /** 状态：0草稿 1已发布 2已公示 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（草稿/已发布/已公示）；未回填时为 null */
    /** 状态文案 */
    private String statusText;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
