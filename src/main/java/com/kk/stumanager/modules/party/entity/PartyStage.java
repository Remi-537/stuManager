package com.kk.stumanager.modules.party.entity;

/**
 * 入党五阶段枚举（第 17 课）。
 *
 * 【线性长状态机】入党流程只能逐级前进：入党申请人(1)→积极分子(2)→发展对象(3)→预备党员(4)→正式党员(5)。
 * 纯线性推进用 next()（code+1 再 of 一次），不需要分支转移表 Map——
 * 对比资助模块 AidFundStatus：有分支（通过/不通过）才用 ALLOWED 转移表。
 */
public enum PartyStage {

    APPLICANT(1, "入党申请人"),
    ACTIVE_MEMBER(2, "积极分子"),
    TARGET(3, "发展对象"),
    PROBATION(4, "预备党员"),
    FULL_MEMBER(5, "正式党员");

    private final int code;
    private final String text;

    PartyStage(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：阶段码 → 枚举（未知码抛异常，防御式编程） */
    public static PartyStage of(int code) {
        for (PartyStage s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的入党阶段: " + code);
    }

    /** 下一阶段；已是正式党员(5) 返回 null——Service 拿 null 就知"流程走完" */
    public PartyStage next() {
        if (code >= 5) {
            return null;
        }
        return PartyStage.of(code + 1);
    }
}
