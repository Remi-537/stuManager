package com.kk.stumanager.modules.enlist.entity;

import java.util.Map;
import java.util.Set;

/**
 * 应征登记状态机枚举（第 38 课）。
 *
 * 【状态机形状】主干线性 + 一条驳回旁路（分支状态机，转移表表达）：
 * <pre>
 *   已登记(0) ──初审──> 初审通过(1) ──终审──> 终审通过(2) ──标记──> 已入伍(3)
 *       │                  │
 *       └────────┬─────────┘
 *              驳回(9)【终态】
 * </pre>
 *
 * 【为什么驳回是终态】驳回后的记录是历史事实（谁驳的、为什么驳），
 * 学生再报名应产生**新记录**而不是把旧记录改回来——与重点建档"一行 = 一个周期"同理，
 * 时间线清晰、可追溯。
 *
 * 【与 LeaveStatus 同族】有分支（驳回旁路）用转移表，不用线性 next()。
 */
public enum EnlistStatus {

    REGISTERED(0, "已登记"),
    CONFIRMED(1, "初审通过"),
    AUDITED(2, "终审通过"),
    ENLISTED(3, "已入伍"),
    REJECTED(9, "已驳回");

    private final int code;
    private final String text;

    EnlistStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EnlistStatus of(int code) {
        for (EnlistStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的应征登记状态码: " + code);
    }

    /** 转移表：主干推进 + 0/1 可驳回；2 只能入伍；3/9 为终态 */
    private static final Map<EnlistStatus, Set<EnlistStatus>> TRANSITIONS = Map.of(
            REGISTERED, Set.of(CONFIRMED, REJECTED),
            CONFIRMED, Set.of(AUDITED, REJECTED),
            AUDITED, Set.of(ENLISTED),
            ENLISTED, Set.of(),
            REJECTED, Set.of()
    );

    /** 转移合法性：由转移表推导，保证状态图只有一个数据源 */
    public boolean canTransitTo(EnlistStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isFinal() {
        return TRANSITIONS.getOrDefault(this, Set.of()).isEmpty();
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (EnlistStatus x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
