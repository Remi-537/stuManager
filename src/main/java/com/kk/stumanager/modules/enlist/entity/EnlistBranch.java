package com.kk.stumanager.modules.enlist.entity;

/**
 * 军种意向枚举（第 38 课）。
 *
 * 【知识点：封闭集合枚举化】军种集合由政策决定、系统内稳定，
 * 用枚举集中取值与文案（字典表适合运营频繁改配的场景）。
 */
public enum EnlistBranch {

    ARMY(1, "陆军"),
    NAVY(2, "海军"),
    AIR_FORCE(3, "空军"),
    ROCKET_FORCE(4, "火箭军"),
    ARMED_POLICE(5, "武警"),
    OTHER(6, "其他");

    private final int code;
    private final String text;

    EnlistBranch(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EnlistBranch of(int code) {
        for (EnlistBranch b : values()) {
            if (b.code == code) {
                return b;
            }
        }
        throw new IllegalArgumentException("未知的军种意向码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (EnlistBranch x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
