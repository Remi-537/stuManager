package com.kk.stumanager.modules.aid.entity;

import java.util.Map;
import java.util.Set;

/**
 * 资助申请状态机枚举（第 16 课）。
 *
 * 【总纲】资助申请的一生（三级评审，全项目最长的审批链）：
 *   待评议(0) ──班级通过──> 待学院审核(1) ──学院通过──> 待学校审定(2) ──学校通过──> 已通过(3)
 *       │                        │                        │
 *       └─────── 任一级不通过 → 未通过(4)（终态）───────────┘
 * "待X审核"与 aid_review.review_level（1班级 2学院 3学校）一一对应。
 */
public enum AidApplicationStatus {

    PENDING_CLASS(0, "待评议"),
    PENDING_COLLEGE(1, "待学院审核"),
    PENDING_SCHOOL(2, "待学校审定"),
    APPROVED(3, "已通过"),
    REJECTED(4, "未通过");

    private final int code;
    private final String text;

    AidApplicationStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：状态码 → 枚举（未知码抛异常，防御式编程） */
    public static AidApplicationStatus of(int code) {
        for (AidApplicationStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的资助申请状态码: " + code);
    }

    /** 转移表：三个待审状态"通过→下一级、不通过→未通过"；已通过/未通过是终态 */
    private static final Map<AidApplicationStatus, Set<AidApplicationStatus>> ALLOWED = Map.of(
            PENDING_CLASS, Set.of(PENDING_COLLEGE, REJECTED),
            PENDING_COLLEGE, Set.of(PENDING_SCHOOL, REJECTED),
            PENDING_SCHOOL, Set.of(APPROVED, REJECTED),
            APPROVED, Set.of(),
            REJECTED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains） */
    public boolean canTransitTo(AidApplicationStatus target) {
        Set<AidApplicationStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
