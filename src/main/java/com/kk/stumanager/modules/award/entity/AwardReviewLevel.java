package com.kk.stumanager.modules.award.entity;

/**
 * 审核层级枚举（第 25 课）：学院(1) → 学校(2)。
 *
 * 【为什么用枚举而不是 1/2 裸数字】审核层级决定两件事：
 *   ① 谁能审（学院级=dean/secretary 本院；学校级=admin）；
 *   ② 当前申请状态是否允许这次审核（学院级要求 status=0，学校级要求 status=1）。
 * 用枚举把"层级"这个业务概念固定下来，Service 里写 `if (level == COLLEGE)` 比 `== 1` 可读。
 */
public enum AwardReviewLevel {

    COLLEGE(1, "学院"),
    SCHOOL(2, "学校");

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
