package com.kk.stumanager.modules.employment.entity;

import java.util.Map;

/**
 * 就业单位性质（第 83 课）：个体工商户数量是「网签完成」的子集。
 */
public enum EmployerNature {

    INDIVIDUAL(1, "个体工商户"),
    ENTERPRISE(2, "企业"),
    PUBLIC_INSTITUTION(3, "机关事业单位"),
    OTHER(4, "其他");

    private static final Map<String, EmployerNature> BY_TEXT = Map.of(
            "个体工商户", INDIVIDUAL,
            "个体", INDIVIDUAL,
            "企业", ENTERPRISE,
            "公司", ENTERPRISE,
            "机关事业单位", PUBLIC_INSTITUTION,
            "机关", PUBLIC_INSTITUTION,
            "事业单位", PUBLIC_INSTITUTION,
            "其他", OTHER
    );

    private final int code;
    private final String text;

    EmployerNature(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EmployerNature of(int code) {
        for (EmployerNature n : values()) {
            if (n.code == code) return n;
        }
        throw new IllegalArgumentException("未知的单位性质码: " + code);
    }

    /** 文本 → 枚举（导入用；未知返回 null） */
    public static EmployerNature ofText(String text) {
        return text == null ? null : BY_TEXT.get(text.trim());
    }

    /** 编码→文案 空安全翻译：null 表示未填写 */
    public static String textOf(Integer code) {
        if (code == null) return "—";
        for (EmployerNature n : values()) {
            if (n.code == code) return n.text;
        }
        return "未知";
    }
}
