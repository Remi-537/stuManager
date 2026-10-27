package com.kk.stumanager.modules.keyed.entity;

/**
 * 重点关注关注类别枚举（第 37 课）。
 *
 * 【知识点：封闭集合用枚举不用字典表】类别集合稳定且无运营改配需求，
 * 用枚举集中管理取值与文案，编译期就能拦住非法码（字典表适合"运营要改"的场景）。
 */
public enum KeyedCategory {

    PSYCHOLOGY(1, "心理健康"),
    RELIGION(2, "宗教信仰"),
    PHYSICAL(3, "身体疾病"),
    ACADEMIC(4, "学业困难"),
    BEHAVIOR(5, "行为困难"),
    ECONOMIC(6, "经济困难"),
    OTHER(7, "其他");

    private final int code;
    private final String text;

    KeyedCategory(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static KeyedCategory of(int code) {
        for (KeyedCategory c : values()) {
            if (c.code == code) {
                return c;
            }
        }
        throw new IllegalArgumentException("未知的重点关注类别码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (KeyedCategory x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
