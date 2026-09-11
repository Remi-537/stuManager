package com.kk.stumanager.modules.media.entity;

/**
 * 媒体平台枚举（第 39 课）。
 *
 * 封闭集合枚举化，集中取值与文案。
 */
public enum MediaPlatform {

    WECHAT(1, "微信公众号"),
    DOUYIN(2, "抖音"),
    BILIBILI(3, "B站"),
    WEIBO(4, "微博"),
    REDNOTE(5, "小红书"),
    OTHER(6, "其他");

    private final int code;
    private final String text;

    MediaPlatform(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static MediaPlatform of(int code) {
        for (MediaPlatform p : values()) {
            if (p.code == code) {
                return p;
            }
        }
        throw new IllegalArgumentException("未知的媒体平台码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (MediaPlatform x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
