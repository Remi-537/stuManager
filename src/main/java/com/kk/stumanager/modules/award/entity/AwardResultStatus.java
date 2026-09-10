package com.kk.stumanager.modules.award.entity;

/**
 * 获奖结果状态机枚举（第 25 课）：待公示(0) → 公示中(1) → 已生效(2)。
 *
 * 【纯线性三步】与 AssessSchemeStatus（草稿→启用→锁定）同族，但这里用 next() 表达：
 * 状态少、无分支时，next() 比转移表更省——**一个 switch 就是状态图本身**。
 * 对比：AwardItemStatus 有"取消"旁路，就必须用转移表（next() 表达不了分支）。
 *
 * 【业务语义】公示是"异议窗口"：待公示=名单已定但未公开；公示中=已公开，
 * 任何人可提异议（本模块暂不做异议处理，留扩展点）；已生效=公示期满发文，
 * 结果不可再改（要改只能走线下纠错流程 + 补录）。
 */
public enum AwardResultStatus {

    PENDING(0, "待公示"),
    PUBLICITY(1, "公示中"),
    EFFECTIVE(2, "已生效");

    private final int code;
    private final String text;

    AwardResultStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static AwardResultStatus of(int code) {
        for (AwardResultStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的获奖结果状态码: " + code);
    }

    /** 线性状态机：下一个状态（终态返回 null——调用方据此判断"已到终点"） */
    public AwardResultStatus next() {
        switch (this) {
            case PENDING:
                return PUBLICITY;
            case PUBLICITY:
                return EFFECTIVE;
            default:
                return null;
        }
    }

    /** 转移合法性：直接由 next() 推导，保证"状态图只有一个数据源" */
    public boolean canTransitTo(AwardResultStatus target) {
        return next() == target;
    }

    /** 终态判断：已生效不可再流转 */
    public boolean isFinal() {
        return next() == null;
    }
}
