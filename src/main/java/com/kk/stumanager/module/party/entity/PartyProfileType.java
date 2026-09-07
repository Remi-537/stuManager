package com.kk.stumanager.module.party.entity;

// ============================================================
// 第 17 课 · 党团模块 档案身份枚举
// 说明：枚举骨架已写好；常量/字段/构造器/getter/of() 由你写。
// 【知识点】用枚举的选择标准（复习第 13 课）：
//   身份只有党员/预备党员/团员三类，固定且会参与逻辑判断 → 枚举。
// ============================================================
public enum PartyProfileType {

    // ── 三个常量 ──────────────────────────────────────────────
    // MEMBER(1, "党员"),
    // PROBATIONARY(2, "预备党员"),
    // LEAGUE(3, "团员");

    // ── 字段 + 构造器 + getter ─────────────────────────────────
    // private final int code;
    // private final String text;
    //
    // PartyProfileType(int code, String text) {
    //     this.code = code;
    //     this.text = text;
    // }
    //
    // public int getCode() {
    //     return code;
    // }
    //
    // public String getText() {
    //     return text;
    // }

    // ── of()：状态码 → 枚举 ───────────────────────────────────
    // public static PartyProfileType of(int code) {
    //     for (PartyProfileType t : values()) {
    //         if (t.code == code) {
    //             return t;
    //         }
    //     }
    //     throw new IllegalArgumentException("未知的档案身份: " + code);
    // }
}
