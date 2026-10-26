package com.kk.stumanager.modules.aid.entity;

import java.util.Map;
import java.util.Set;

/**
 * 资助申请状态机枚举（第 16 课）。
 *
 * 【总纲】资助申请的一生（三级评审，全项目最长的审批链）：
 *   待评议(0) ──班级通过──> 待学院审核(1) ──学院通过──> 待学院复审(2) ──复审通过──> 已通过(3)
 *       │                        │                        │
 *       └─────── 任一级不通过 → 未通过(4)（终态）───────────┘
 * "待X审核"与 aid_review.review_level（1班级评议 2学院审核 3学院复审）一一对应。
 * 第 43 课"院级收口"：第三级由"学校审定"改名为"学院复审"（状态码 2 不变、库值零迁移）。
 * （本文件曾被外部工具以 a→i 方式字符级损坏，第 43 课按 git 内容重写。）
 */
public enum AidApplicationStatus {

    PENDING_CLASS(0, "待评议"),
    PENDING_FIRST(1, "待学院审核"),
    PENDING_FINAL(2, "待学院复审"),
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

    /**
     * 状态码 → 展示文案（列表翻译专用，M-25）。
     * null 或未知脏码一律返回"未知"，绝不抛异常（避免脏状态整页 500）。
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (AidApplicationStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    /**
     * 转移表：
     *  - 兼容原三级评审：待评议/待学院审核/待学院复审均可逐级推进；
     *  - 第 68 课起改为**单级审核**：任一待审状态可直接通过（→已通过）或驳回（→未通过）。
     */
    private static final Map<AidApplicationStatus, Set<AidApplicationStatus>> ALLOWED = Map.of(
            PENDING_CLASS, Set.of(PENDING_FIRST, APPROVED, REJECTED),
            PENDING_FIRST, Set.of(PENDING_FINAL, APPROVED, REJECTED),
            PENDING_FINAL, Set.of(APPROVED, REJECTED),
            APPROVED, Set.of(),
            REJECTED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains） */
    public boolean canTransitTo(AidApplicationStatus target) {
        Set<AidApplicationStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
