package com.kk.stumanager.modules.award.entity;

/**
 * 审核层级枚举（第 25 课）：学院审核(1) → 学院复审(2)。
 *
 * 【为什么用枚举而不是 1/2 裸数字】审核层级决定两件事：
 *   ① 谁能审（两级都是 dean/secretary 本院——业务最高院级，admin 仅系统兜底）；
 *   ② 当前申请状态是否允许这次审核（学院审核要求 status=0，复审要求 status=1）。
 * 用枚举把"层级"这个业务概念固定下来，Service 里写 `if (level == FIRST)` 比 `== 1` 可读。
 */
public enum AwardReviewLevel {

    FIRST(1, "学院审核"),
    FINAL(2, "学院复审");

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
