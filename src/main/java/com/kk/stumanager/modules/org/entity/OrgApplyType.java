package com.kk.stumanager.modules.org.entity;

/**
 * 组织申请类型枚举（第 35 课）。
 *
 * 成立与解散共用一张 org_apply，靠 apply_type 区分；
 * 两者的审批副作用不同（成立=建组织+申请人入册，解散=组织置解散+成员全部退出），在 Service 分支处理。
 */
public enum OrgApplyType {

    /** 成立：通过后自动建 org_unit，申请人自动成为负责人 */
    CREATE(1, "成立"),

    /** 解散：通过后组织置"已解散"，在册成员全部置"已退出" */
    DISSOLVE(2, "解散");

    private final int code;
    private final String text;

    OrgApplyType(int code, String text) {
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
    public static OrgApplyType of(int code) {
        for (OrgApplyType t : values()) {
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
        for (OrgApplyType t : values()) {
            if (t.code == code) {
                return t.text;
            }
        }
        return "未知";
    }
}
