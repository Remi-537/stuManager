package com.kk.stumanager.modules.org.entity;

/**
 * 入社/任职申请类型枚举（第 35 课补充）。
 *
 * 两类申请共用 org_member_apply 一张表，靠 apply_type 区分；
 * 审批人不同：入社 = 组织管理身份（正职/副职/团委副书记）或院级；
 * 任职 = 组织正职/团委副书记或院级（人事是建制，副职不能批）。
 */
public enum OrgMemberApplyType {

    /** 入社：通过后自动成为成员（rank=5）；在册成员不能重复申请 */
    JOIN(1, "入社"),

    /** 任职：通过后把申请人身份改为目标 rank（1正职 2副职 3团委副书记） */
    POSITION(2, "任职");

    private final int code;
    private final String text;

    OrgMemberApplyType(int code, String text) {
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
     * @param code 申请类型码
     * @return 对应枚举
     */
    public static OrgMemberApplyType of(int code) {
        for (OrgMemberApplyType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的申请类型码: " + code);
    }

    /**
     * 码 → 展示文案；非法码返回"未知"。
     *
     * @param code 申请类型码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (OrgMemberApplyType t : values()) {
            if (t.code == code) {
                return t.text;
            }
        }
        return "未知";
    }
}
