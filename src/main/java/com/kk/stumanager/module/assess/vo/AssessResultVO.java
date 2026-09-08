package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评结果 VO（分页列表项）。
 * studentName/className 由 XML JOIN 带出；statusText 由 Service 翻译。
 */
@Data
public class AssessResultVO {

    private Long id;

    private Long schemeId;

    private Long studentId;

    /** 学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    /** 总分（计算时快照） */
    private BigDecimal totalScore;

    /** 班级排名（同分并列） */
    private Integer classRank;

    /** 学院排名（同分并列） */
    private Integer collegeRank;

    /** 状态：0草稿 1已发布 2已公示 */
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private LocalDateTime createTime;
}
