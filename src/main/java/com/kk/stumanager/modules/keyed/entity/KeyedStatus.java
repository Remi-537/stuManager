package com.kk.stumanager.modules.keyed.entity;

import java.util.Map;
import java.util.Set;

/**
 * 重点关注状态枚举（第 37 课）。
 *
 * 【状态机形状】只有两个状态，但有"解除后是否可回退"的分支决策：
 *   在档(0) ──解除──> 已解除(1)；已解除(1) ──(不允许)──> 在档(0)。
 *
 * 【为什么不做"重新在档"】已解除的档案是历史事实（何时解除、谁解除的），
 * 学生再次出现同类问题应**新建一条档案**，而不是把旧档案改回来——
 * 这样每个"在档周期"独立成行，跟踪记录不会跨越周期混在一起（一行 = 一个完整关注周期）。
 *
 * 【与 AwardItemStatus 同族】有"禁止回退"约束的用转移表（Map）表达，
 * 而不是线性 next()——转移表让"哪些流转合法"一眼可见。
 */
public enum KeyedStatus {

    ACTIVE(0, "在档"),
    RESOLVED(1, "已解除");

    private final int code;
    private final String text;

    KeyedStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static KeyedStatus of(int code) {
        for (KeyedStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的重点关注状态码: " + code);
    }

    /** 转移表：在档 → 已解除；已解除是终态（不允许回退） */
    private static final Map<KeyedStatus, Set<KeyedStatus>> TRANSITIONS = Map.of(
            ACTIVE, Set.of(RESOLVED),
            RESOLVED, Set.of()
    );

    /** 转移合法性：由转移表推导，保证状态图只有一个数据源 */
    public boolean canTransitTo(KeyedStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isFinal() {
        return TRANSITIONS.getOrDefault(this, Set.of()).isEmpty();
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (KeyedStatus x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
