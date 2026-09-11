package com.kk.stumanager.modules.aid.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评审记录实体：与 aid_review 表一一对应。
 *
 * 【通用审批记录模式】bizType + bizId 让一张表同时服务困难认定（difficulty）与
 * 资助申请（aid）两条线；只 insert 不改不删（与 leave_approve 同铁律），
 * 多级评审 = 同一对象多行记录，reviewLevel 区分级别。
 */
@Data
public class AidReview {

    /** 主键 */
    private Long id;

    /** 业务类型：difficulty=困难认定评审，aid=资助申请评审 */
    private String bizType;

    /** 业务对象ID（difficulty→aid_difficulty_apply.id；aid→aid_application.id） */
    private Long bizId;

    /** 评审级别：1班级评议 2学院审核 3学院复审 */
    private Integer reviewLevel;

    /** 评审人ID（→sys_user.id） */
    private Long reviewerId;

    /** 结论：1通过 0不通过 */
    private Integer result;

    /** 评审意见 */
    private String opinion;

    /** 评审时间 */
    private LocalDateTime reviewTime;
}
