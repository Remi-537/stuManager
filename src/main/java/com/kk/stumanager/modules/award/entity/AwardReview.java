package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审核记录实体：与 award_review 表一一对应。
 *
 * 【知识点】本表只有 insert + 查询，没有 update/delete（Mapper 里也不提供）：
 *   审核意见是"审计证据"——事后追责、论文答辩演示都靠它。
 *   允许改的话，就失去了"当时是谁、基于什么材料、给了什么意见"的可信度。
 *   这就是"审计数据 append-only（只追加）"原则，与 disc_decision 同源。
 *
 * 【为什么不用一张通用 review 表给 aid/disc/award 共用？】
 *   理论可行（biz_type + biz_id），但三个模块的审核层级语义不同
 *   （aid 是评议/审核/复审，award 原为学院审核/学院复审两级、第 44 课项 9 起合并为单级审核，
 *    disc 是审议/审批），
 *   强行共用会让字段含义变模糊（level 到底指什么？）。
 *   现阶段各模块独立表 + 统一的"只增不改"约束，是更稳的工程选择。
 */
@Data
public class AwardReview {

    /** 主键 */
    private Long id;

    /** 申请ID（→award_application.id） */
    private Long applicationId;

    /** 审核层级：1学院审核 2学院复审；第 44 课项 9 单级审核后新记录统一落 2（历史值仅审计留痕） */
    private Integer reviewLevel;

    /** 审核人用户ID（→sys_user.id，审计） */
    private Long reviewerId;

    /** 审核结论：1通过 2驳回 */
    private Integer result;

    /** 审核意见 */
    private String opinion;

    /** 创建时间 */
    private LocalDateTime createTime;
}
