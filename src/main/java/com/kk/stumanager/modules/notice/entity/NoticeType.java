package com.kk.stumanager.modules.notice.entity;

/**
 * 公告类型枚举（第 44 课⑥）：1公告 2通知 3紧急。
 *
 * 项目"四件套"惯例：code/text/of()/textOf()——编码入库、文案出库，前端标签不翻译数字。
 */
public enum NoticeType {

    ANNOUNCEMENT(1, "公告"),
    NOTICE(2, "通知"),
    URGENT(3, "紧急");

    private final int code;
    private final String text;

    NoticeType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static NoticeType of(int code) {
        for (NoticeType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的公告类型: " + code);
    }

    /** 编码→文案 空安全翻译：查不到返回"未知"，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (NoticeType t : values()) {
            if (t.code == code) {
                return t.text;
            }
        }
        return "未知";
    }
}
