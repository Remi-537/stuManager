package com.kk.stumanager.modules.award.entity;

/**
 * 审核结论枚举（第 25 课）：通过(1) / 驳回(2)。
 *
 * 【与"审核层级"分开建枚举】层级（谁审）和结论（审成什么）是两个正交维度，
 * 各建一个枚举比塞进一个枚举的 4 个组合（学院通过/学院驳回/复审通过/复审驳回）更好：
 *   ① 组合枚举会随层级增加而爆炸（三个层级就是 6 个常量）；
 *   ② 状态机转移表用"结论"单参数推目标状态——第 44 课项 9 单级审核后，
 *      通过→复审通过(3)、驳回→复审驳回(4)，不再看层级（两级时代是"层级+结论"两参数）。
 */
public enum AwardReviewResult {

    PASS(1, "通过"),
    REJECT(2, "驳回");

    private final int code;
    private final String text;

    AwardReviewResult(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static AwardReviewResult of(int code) {
        for (AwardReviewResult r : values()) {
            if (r.code == code) {
                return r;
            }
        }
        throw new IllegalArgumentException("未知的审核结论: " + code);
    }
}
