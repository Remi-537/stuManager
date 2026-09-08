package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 申请 VO（分页列表项）。
 * itemName/studentName/className 由 XML JOIN 带出；类型与状态文案由 Service 翻译。
 */
@Data
public class AwardApplicationVO {

    private Long id;

    private Long itemId;

    /** 奖项名称（JOIN 带出） */
    private String itemName;

    private Long studentId;

    /** 学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    /** 学院名称（JOIN 带出，便于学院审核时确认归属） */
    private String collegeName;

    /** 1自荐 2辅导员推荐 */
    private Integer applyType;

    /** 申请方式文案（Service 翻译） */
    private String applyTypeText;

    private String reason;

    private String materials;

    /** 状态机：0待审核 1学院通过 2学院驳回 3学校通过 4学校驳回 5已获奖 6未获奖 */
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    /** 推荐人用户ID */
    private Long recommendBy;

    /** 推荐人姓名（JOIN 带出） */
    private String recommendByName;

    private LocalDateTime createTime;
}
