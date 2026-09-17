package com.kk.stumanager.modules.org.entity;

/**
 * 组织申请状态枚举（第 35 课）。
 *
 * 状态流转：0 待审批 → 1 已通过 / 2 已驳回（终态）；0 → 3 已撤回（申请人主动）。
 * 驳回后要再申请就新建一张申请单——申请单是"一次性票据"，不回收复用。
 */
public enum OrgApplyStatus {

    /** 待审批：院团委（secretary）待办 */
    PENDING(0, "待审批"),

    /** 已通过：审批副作用已生效（组织已建/已解散） */
    APPROVED(1, "已通过"),

    /** 已驳回：review_opinion 必有值 */
    REJECTED(2, "已驳回"),

    /** 已撤回：申请人主动撤回 */
    /** L-01：当前不可达（无撤回端点）—— 保留为扩展位，勿静默删除（历史脏数据 of() 需要它） */
    WITHDRAWN(3, "已撤回");

    private final int code;
    private final String text;

    OrgApplyStatus(int code, String text) {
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
    public static OrgApplyStatus of(int code) {
        for (OrgApplyStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的申请状态码: " + code);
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
        for (OrgApplyStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }
}