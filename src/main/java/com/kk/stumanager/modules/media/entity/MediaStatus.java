package com.kk.stumanager.modules.media.entity;

/**
 * 媒体运营状态枚举（第 39 课）。
 *
 * 与应征状态机不同：这里只是标签（无强制流转），
 * 教师登记时可任意指定，编辑时可自由切换。
 */
public enum MediaStatus {

    ACTIVE(0, "在运营"),
    SUSPENDED(1, "已停更"),
    CANCELLED(2, "已注销");

    private final int code;
    private final String text;

    MediaStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static MediaStatus of(int code) {
        for (MediaStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的媒体状态码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (MediaStatus x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
