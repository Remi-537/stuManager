package com.kk.stumanager.modules.disc.entity;

public enum DiscAppealStatus {

    PENDING(0, "待处理"),
    HANDLED(1, "已处理");

    private final int code;
    private final String text;

    DiscAppealStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static DiscAppealStatus of(int code) {
        for (DiscAppealStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的申诉状态码: " + code);
    }
}
