package com.kk.stumanager.modules.activity.entity;

/**
 * PU 流水发放状态枚举（第 60 课）。
 *
 * 【为什么必须有"待发放"这一档】签到/签退只是"学生确实到场"的证据，不等于"组织认可给分"。
 * 按用户口径：签到 → 待发放(0) → 主办组织管理员确认 → 已到账(1)；
 * 已到账后若发现异常（冒名、活动未实际开展），用**负值冲正**留痕，原记录置"已撤销(2)"。
 *
 * 【评奖口径】学年汇总只累加 status=1（见 ActPuLedgerMapper.sumIssued），
 * 因此"待发放"不会提前影响评奖资格 —— 这一点要在学生端文案里说明白，避免误判系统算错。
 */
public enum PuLedgerStatus {

    /** 待发放：签到/签退已产生，等主办组织管理员确认 */
    PENDING(0, "待发放"),

    /** 已到账：计入学年 PU 汇总（评奖资格线与"我的 PU"都只看这一档） */
    ISSUED(1, "已到账"),

    /** 已撤销：已插入负值冲正，不再计入汇总（历史金额不改，靠冲正行留痕） */
    REVOKED(2, "已撤销");

    /** 入库码 */
    private final int code;

    /** 展示文案 */
    private final String text;

    PuLedgerStatus(int code, String text) {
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
     * @param code 发放状态码
     * @return 对应枚举
     * @throws IllegalArgumentException 非法状态码（脏数据要暴露，不返回 null 埋雷）
     */
    public static PuLedgerStatus of(int code) {
        for (PuLedgerStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的 PU 发放状态码: " + code);
    }

    /**
     * 码 → 展示文案（列表展示；非法码返回"未知"，不因脏数据整体报错）。
     *
     * @param code 发放状态码（可空）
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (PuLedgerStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }
}
