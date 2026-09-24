package com.kk.stumanager.modules.activity.entity;

/**
 * 报名状态枚举（第 32 课）。
 *
 * 【知识点：取消为什么不删行？】
 *   报名表用"改状态"而不是"DELETE"表达取消：
 *     ① 保留痕迹——谁报过又取消了，是可追溯的行为数据（和"评审留痕"同一个思想）；
 *     ② 唯一键 uk_activity_student 才能持续生效——如果取消就删行，
 *        同一学生反复"报名→取消→报名"会在并发下绕过唯一键校验；
 *     ③ 恢复报名时只需把 status 改回 1，不用插新行。
 */
public enum ActSignupStatus {

    /** 已报名：占名额（signup_count 已 +1） */
    SIGNED(1, "已报名"),
    /** 已取消：不占名额（signup_count 已 -1） */
    CANCELED(2, "已取消"),
    /** 已签到：活动现场扫码核销，仍然占名额（第 60 课起由签到端点写入；不开签退的活动到此为终态） */
    CHECKED_IN(3, "已签到"),
    /**
     * 已签退（第 60 课新增）：仅"需要签退"的活动可达。
     *
     * 【计分口径】need_checkout=1 的活动**签退成功才计分**——只签到不签退不计分，
     * 否则"签到就走"也能拿分，签退形同虚设。
     */
    CHECKED_OUT(4, "已签退");

    /** 入库码 */
    private final int code;
    /** 展示文案 */
    private final String text;

    ActSignupStatus(int code, String text) {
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
     * 码 → 枚举。
     *
     * @param code 报名状态码
     * @return 对应枚举
     * @throws IllegalArgumentException 非法状态码
     */
    public static ActSignupStatus of(int code) {
        for (ActSignupStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的报名状态码: " + code);
    }

    /**
     * 码 → 展示文案（列表页展示；非法码返回"未知"，不因脏数据整体报错）。
     *
     * @param code 报名状态码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (ActSignupStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    /** 是否"占名额"的有效报名（已报名 / 已签到 / 已签退）——容量判断与计数口径都以它为准 */
    public boolean isActive() {
        return this == SIGNED || this == CHECKED_IN || this == CHECKED_OUT;
    }
}
