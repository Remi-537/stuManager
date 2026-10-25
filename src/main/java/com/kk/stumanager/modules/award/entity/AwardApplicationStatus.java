package com.kk.stumanager.modules.award.entity;

import lombok.Getter;

import java.util.Map;
import java.util.Set;

/**
 * 报名申请状态机：
 *   0 待一审 → 1 一审通过（待二审）→ 2 二审通过
 *   0 → 3 一审驳回；1 → 4 二审驳回；3/4 可重新提交回到 0。
 */
@Getter
public enum AwardApplicationStatus {

    PENDING(0, "待一审"),
    LEVEL1_PASSED(1, "待二审"),
    APPROVED(2, "已通过"),
    LEVEL1_REJECTED(3, "一审驳回"),
    LEVEL2_REJECTED(4, "二审驳回");

    private final int code;
    private final String text;

    AwardApplicationStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    private static final Map<AwardApplicationStatus, Set<AwardApplicationStatus>> ALLOWED = Map.of(
            PENDING, Set.of(LEVEL1_PASSED, LEVEL1_REJECTED),
            LEVEL1_PASSED, Set.of(APPROVED, LEVEL2_REJECTED),
            APPROVED, Set.of(),
            LEVEL1_REJECTED, Set.of(PENDING),
            LEVEL2_REJECTED, Set.of(PENDING)
    );

    public boolean canTransitTo(AwardApplicationStatus target) {
        Set<AwardApplicationStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }

    public static AwardApplicationStatus of(int code) {
        for (AwardApplicationStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的报名状态码: " + code);
    }

    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (AwardApplicationStatus status : values()) {
            if (status.code == code) {
                return status.text;
            }
        }
        return "未知";
    }
}
