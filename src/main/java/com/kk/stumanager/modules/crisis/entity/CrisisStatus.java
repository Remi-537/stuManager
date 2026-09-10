package com.kk.stumanager.modules.crisis.entity;

/**
 * 突发事件状态机枚举（第 26 课）。
 *
 * 【总纲】纯线性四步，无分支、无回退：
 *   待处置(0) ──添加处置记录──> 处置中(1) ──标记已处置──> 已处置(2) ──提交总结──> 已复盘(3)
 *
 * 【为什么没有"草稿"】危机事件**上报即存**——晚一分钟都是风险。
 * 其他模块的草稿态是"还没想好"，危机事件不存在"还没想好"这种奢侈。
 *
 * 【与 AwardResultStatus 同族】线性状态机用 next() 表达，一个 switch 就是状态图；
 * 有分支的（AwardItemStatus 的"取消"）才需要转移表。
 */
public enum CrisisStatus {

    PENDING(0, "待处置"),
    HANDLING(1, "处置中"),
    HANDLED(2, "已处置"),
    REVIEWED(3, "已复盘");

    private final int code;
    private final String text;

    CrisisStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static CrisisStatus of(int code) {
        for (CrisisStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的危机事件状态码: " + code);
    }

    /** 线性状态机：下一个状态（终态返回 null） */
    public CrisisStatus next() {
        switch (this) {
            case PENDING:
                return HANDLING;
            case HANDLING:
                return HANDLED;
            case HANDLED:
                return REVIEWED;
            default:
                return null;
        }
    }

    /** 转移合法性：由 next() 推导，保证状态图只有一个数据源 */
    public boolean canTransitTo(CrisisStatus target) {
        return next() == target;
    }

    public boolean isFinal() {
        return next() == null;
    }
}
