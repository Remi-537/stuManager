package com.kk.stumanager.modules.employment.entity;

/**
 * 去向类型枚举（第 40 课）。
 */
public enum EmploymentType {

    EMPLOYED(1, "就业"),
    FURTHER_STUDY(2, "升学"),
    CIVIL_SERVICE(3, "考公"),
    ENTREPRENEURSHIP(4, "创业"),
    SEEKING(5, "待就业"),
    OTHER(6, "其他");

    private final int code;
    private final String text;

    EmploymentType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static EmploymentType of(int code) {
        for (EmploymentType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的去向类型码: " + code);
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (EmploymentType x : values()) {
            if (code != null && x.code == code) {
                return x.text;
            }
        }
        return "未知";
    }
}
