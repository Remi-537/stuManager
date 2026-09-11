package com.kk.stumanager.modules.employment.entity;

import java.util.Map;
import java.util.Set;

/**
 * 就业升学状态机枚举（第 40 课）。
 *
 * <pre>
 *   待确认(0) ──确认──> 已确认(1)
 *       │
 *       └──驳回──> 已驳回(2)【可重新填报 = 新记录】
 * </pre>
 */
public enum EmploymentStatus {

    PENDING(0, "待确认"),
    CONFIRMED(1, "已确认"),
    REJECTED(2, "已驳回");

    private final int code;
    private final String text;

    EmploymentStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EmploymentStatus of(int code) {
        for (EmploymentStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的就业状态码: " + code);
    }

    private static final Map<EmploymentStatus, Set<EmploymentStatus>> TRANSITIONS = Map.of(
            PENDING, Set.of(CONFIRMED, REJECTED),
            CONFIRMED, Set.of(),
            REJECTED, Set.of()
    );

    public boolean canTransitTo(EmploymentStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (EmploymentStatus x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
