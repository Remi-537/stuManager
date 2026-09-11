package com.kk.stumanager.modules.award.entity;

/**
 * 审核层级枚举（第 25 课）：学院审核(1) → 学院复审(2)。
 *
 * 【第 44 课项 9：单级审核后仅存审计语义】"两级审核"合并为"一次审批定结果"后，
 *   层级不再参与任何流转判定（Service 不据它分流）；枚举保留是因为
 *   award_review.review_level 列 NOT NULL，历史与新审核记录仍要有落值
 *   （新审核统一落 FINAL(2)，与结论 3复审通过/4复审驳回 对齐）。
 *
 * 【旧语义（历史数据）】层级曾决定两件事：
 *   ① 谁能审（两级都是 dean/secretary 本院——业务最高院级，admin 仅系统兜底）；
 *   ② 当前申请状态是否允许这次审核（学院审核要求 status=0，复审要求 status=1）。
 */
public enum AwardReviewLevel {

    FIRST(1, "学院审核"),
    FINAL(2, "审核");

    private final int code;
    private final String text;

    AwardReviewLevel(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static AwardReviewLevel of(int code) {
        for (AwardReviewLevel l : values()) {
            if (l.code == code) {
                return l;
            }
        }
        throw new IllegalArgumentException("未知的审核层级: " + code);
    }
}
