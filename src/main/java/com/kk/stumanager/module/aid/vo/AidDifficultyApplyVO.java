package com.kk.stumanager.module.aid.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 困难认定出参 VO。
 * studentName/className 由 XML JOIN 带出（联表字段装不进实体 → 返回 VO）；
 * levelText/statusText 由 Service 翻译（字典 label / 状态枚举 text）。
 */
@Data
public class AidDifficultyApplyVO {

    private Long id;
    private Long studentId;

    /** 学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    private String reason;

    /** 认定等级编码（字典 difficulty_level） */
    private String level;

    /** 认定等级文案（Service 翻译） */
    private String levelText;

    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private String remark;
    private LocalDateTime createTime;
}
