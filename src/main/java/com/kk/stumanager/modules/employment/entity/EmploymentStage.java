package com.kk.stumanager.modules.employment.entity;

/**
 * 就业协议阶段（第 83 课）：仅「已就业」类型适用。
 *
 * <pre>
 *   1 已申请纸质协议（apply_date 有值）
 *   2 网签完成（stamp_date 有值 = 下载打印、盖章、上传完成）
 * </pre>
 */
public enum EmploymentStage {

    APPLIED(1, "已申请纸质"),
    COMPLETED(2, "网签完成");

    private final int code;
    private final String text;

    EmploymentStage(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 编码→文案 空安全翻译：null 表示不适用 */
    public static String textOf(Integer code) {
        if (code == null) return "—";
        for (EmploymentStage s : values()) {
            if (s.code == code) return s.text;
        }
        return "未知";
    }
}
