package com.kk.stumanager.modules.org.entity;

/**
 * 组织成员状态枚举（第 35 课）。
 *
 * 退出不删行：保留入社/退社痕迹，便于统计"曾经参加过哪些组织"
 * （与 act_signup"取消不删行"是同一个留痕思路）。
 */
public enum OrgMemberStatus {

    /** 在册 */
    ACTIVE(1, "在册"),

    /** 已退出（quit_date 必有值） */
    QUIT(2, "已退出");

    private final int code;
    private final String text;

    OrgMemberStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /**
     * 数据库读出的数字 → 枚举；非法码立刻抛异常。
     *
     * @param code 状态码
     * @return 对应枚举
     */
    public static OrgMemberStatus of(int code) {
        for (OrgMemberStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的成员状态码: " + code);
    }

    /**
     * 码 → 展示文案；非法码返回"未知"。
     *
     * @param code 状态码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (OrgMemberStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }
}
