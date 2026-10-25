package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 评奖审核留痕（append-only）。 */
@Data
public class AwardReview {

    private Long id;
    private Long applicationId;
    /** 1一审（辅导员） 2二审（可配置教师） */
    private Integer level;
    private Long reviewerId;
    /** 1通过 0驳回 */
    private Integer conclusion;
    private String opinion;
    private LocalDateTime reviewTime;
}
