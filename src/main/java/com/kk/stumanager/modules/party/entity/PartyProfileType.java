package com.kk.stumanager.modules.party.entity;

/**
 * 档案身份枚举（第 17 课）。
 * 【枚举选择标准】身份只有三类、固定且参与逻辑判断 → 枚举（复习第 13 课）。
 */
public enum PartyProfileType {

    MEMBER(1, "党员"),
    PROBATIONARY(2, "预备党员"),
    LEAGUE(3, "团员");

    private final int code;
    private final String text;

    PartyProfileType(int code, String text) {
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
    public static PartyProfileType of(int code) {
        for (PartyProfileType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的档案身份: " + code);
    }
}
