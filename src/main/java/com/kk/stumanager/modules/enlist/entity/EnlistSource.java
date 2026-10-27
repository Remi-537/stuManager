package com.kk.stumanager.modules.enlist.entity;

/**
 * 入伍来源枚举（第 75 课）。
 *
 * 需求口径：征兵分地方入伍和学校入伍，来源决定后续学费资助的办理渠道。
 */
public enum EnlistSource {

    LOCAL(1, "地方入伍"),
    SCHOOL(2, "学校入伍");

    private final int code;
    private final String text;

    EnlistSource(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EnlistSource of(int code) {
        for (EnlistSource item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        throw new IllegalArgumentException("未知的入伍来源码: " + code);
    }

    /** 编码→文案 空安全翻译（未知码兜底「未知」） */
    public static String textOf(Integer code) {
        for (EnlistSource item : values()) {
            if (code != null && item.code == code) {
                return item.text;
            }
        }
        return "未知";
    }
}
