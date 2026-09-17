package com.kk.stumanager.modules.aid.entity;

import java.util.Map;
import java.util.Set;

/**
 * 困难认定状态机枚举（第 16 课）。
 *
 * 【总纲】困难认定的一生（两级评审，带分支）：
 *   待评议(0) ──班级通过──> 待学院审核(1) ──学院通过──> 已认定(2)
 *       │                        │
 *       └──班级不通过──> 未通过(3)└──学院不通过──> 未通过(3)
 * 与 AidFundStatus（单向线性）不同：本状态机有分支，待评审状态各有两条出边。
 */
public enum AidDifficultyStatus {

    PENDING_CLASS(0, "待评议"),      // 学生刚提交，等班级民主评议（一级）
    PENDING_COLLEGE(1, "待学院审核"), // 班级通过后转学院（二级）
    PASSED(2, "已认定"),             // 学院通过，等级回填——学生从此有申请资助的资格
    REJECTED(3, "未通过");           // 任一级不通过都到此终态

    private final int code;
    private final String text;

    AidDifficultyStatus(int code, String text) {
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
    public static AidDifficultyStatus of(int code) {
        for (AidDifficultyStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的困难认定状态码: " + code);
    }

    /**
     * 状态码 → 展示文案（列表翻译专用，M-25）。
     * null 或未知脏码一律返回"未知"，绝不抛异常（避免脏状态整页 500）。
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (AidDifficultyStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    /** 转移表：待评议/待学院审核各两个出边（通过/不通过），已认定与未通过是终态 */
    private static final Map<AidDifficultyStatus, Set<AidDifficultyStatus>> ALLOWED = Map.of(
            PENDING_CLASS, Set.of(PENDING_COLLEGE, REJECTED),
            PENDING_COLLEGE, Set.of(PASSED, REJECTED),
            PASSED, Set.of(),
            REJECTED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains） */
    public boolean canTransitTo(AidDifficultyStatus target) {
        Set<AidDifficultyStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
