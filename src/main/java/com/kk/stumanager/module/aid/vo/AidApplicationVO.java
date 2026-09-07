package com.kk.stumanager.module.aid.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资助申请出参 VO。
 * itemName 由 XML JOIN 资助项目带出；difficultyLevelText/statusText 由 Service 翻译。
 */
@Data
public class AidApplicationVO {

    private Long id;
    private Long studentId;

    /** 学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    private Long fundItemId;

    /** 项目名称（JOIN 带出） */
    private String itemName;

    /** 困难等级快照编码 */
    private String difficultyLevel;

    /** 困难等级文案（Service 翻译） */
    private String difficultyLevelText;

    private BigDecimal amount;
    private String reason;
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private String remark;
    private LocalDateTime createTime;
}
