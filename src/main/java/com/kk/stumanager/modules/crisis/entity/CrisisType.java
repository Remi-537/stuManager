package com.kk.stumanager.modules.crisis.entity;

/**
 * 突发事件类型枚举（第 26 课）。
 *
 * 【为什么用枚举而不是字典表】类型集合是**封闭**的（就这几类），且代码里要按类型做统计分支；
 * 枚举能编译期校验、IDE 能跳转。对比：处分级别用字典（可后台增删），
 * 判断标准是"这套取值将来会不会由管理员改"——会改的进字典，不会改的进枚举。
 *
 * 第 71 课：按产品口径移除「自然灾害」，原「其他」从 6 收敛为 5。
 */
public enum CrisisType {

    SAFETY(1, "人身安全"),
    PSYCHOLOGY(2, "心理危机"),
    PUBLIC_OPINION(3, "舆情"),
    PUBLIC_HEALTH(4, "公共卫生"),
    OTHER(5, "其他");

    private final int code;
    private final String text;

    CrisisType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static CrisisType of(int code) {
        for (CrisisType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的危机事件类型: " + code);
    }
}
