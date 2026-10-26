package com.kk.stumanager.modules.keyed.entity;

/**
 * 重点关注关注等级枚举（第 37 课）。
 *
 * 【设计取舍】与危机等级不同，本等级不触发即时通知——
 * 重点关注是"长期跟踪"场景（周报/月报节奏），紧急情况应直接走危机上报（crisis 模块），
 * 两个模块的分工：crisis 管"突发事件"，keyed 管"长期关注"。
 */
public enum KeyedLevel {

    NORMAL(1, "一般"),
    KEY(2, "重点"),
    URGENT(3, "紧急");

    private final int code;
    private final String text;

    KeyedLevel(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static KeyedLevel of(int code) {
        for (KeyedLevel l : values()) {
            if (l.code == code) {
                return l;
            }
        }
        throw new IllegalArgumentException("未知的重点关注等级码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (KeyedLevel x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
