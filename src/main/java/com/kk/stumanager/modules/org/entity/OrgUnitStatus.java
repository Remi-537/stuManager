package com.kk.stumanager.modules.org.entity;

/**
 * 组织状态枚举（第 35 课）。
 *
 * 只有两个值：组织要么在册正常，要么已解散。
 * "待审批"不在这里——成立申请还没通过时，组织行根本不存在（申请单在 org_apply 里），
 * 这是"申请单"与"业务主表"分离的好处：主表里永远只有"已成立"的组织。
 */
public enum OrgUnitStatus {

    /** 正常：在册运作中 */
    NORMAL(1, "正常"),

    /** 已解散：终态；保留档案供历史查询，成员全部置"已退出" */
    DISSOLVED(2, "已解散");

    private final int code;
    private final String text;

    OrgUnitStatus(int code, String text) {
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
    public static OrgUnitStatus of(int code) {
        for (OrgUnitStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的组织状态码: " + code);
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
        for (OrgUnitStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }
}
