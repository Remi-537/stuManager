package com.kk.stumanager.modules.party.entity;

/**
 * 推导身份枚举（第 49 课新增）：党团列表"身份"列的取值，由 Service 按流程进度推导，不落库。
 *
 * 【为什么推导而不落库】旧版把身份写死在 party_profile.profile_type、阶段写在 party_process，
 * 两个维度各写各的 → "当前阶段与档案身份互相打架"的逻辑错误（lesson49 修复点）。
 * 现在 profile_type 只回答"这条档案走不走入党流程"，真实身份单一来源=流程推导（VO.derivedIdentity）。
 */
public enum PartyDerivedIdentity {

    APPLICANT(1, "入党申请人"),
    ACTIVE_MEMBER(2, "入党积极分子"),
    DEVELOP_TARGET(3, "发展对象"),
    DEVELOP_ACCEPTING(4, "发展对象（接收审批中）"),
    PROBATIONARY(5, "预备党员"),
    FULL_MEMBER(6, "正式党员"),
    LEAGUE_MEMBER(7, "团员");

    private final int code;
    private final String text;

    PartyDerivedIdentity(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：身份码 → 枚举（未知码抛异常，防御式编程） */
    public static PartyDerivedIdentity of(int code) {
        for (PartyDerivedIdentity t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的推导身份: " + code);
    }

    /** 文案兜底：未知/为空返回"未知"（编码入库文案出库四件套之 textOf） */
    public static String textOf(Integer code) {
        if (code != null) {
            for (PartyDerivedIdentity t : values()) {
                if (t.code == code) {
                    return t.text;
                }
            }
        }
        return "未知";
    }

    /**
     * 按"当前停留阶段码（进行中/已提交待审行）"推导身份：阶段 4 的活跃行统一给
     * 「发展对象（接收审批中）」——预备党员的接收还没批完，身份仍是发展对象；
     * 推进进 5 后（预备教育考察期）才是预备党员；6 为终态正式党员。
     *
     * @param stage 流程当前停留阶段码 1~6
     */
    public static PartyDerivedIdentity fromStage(int stage) {
        return switch (PartyStage.of(stage)) {
            case APPLICANT -> APPLICANT;
            case ACTIVE_DEVELOP -> ACTIVE_MEMBER;
            case TARGET_CONFIRM -> DEVELOP_TARGET;
            case PROBATION_ACCEPT -> DEVELOP_ACCEPTING;
            case PROBATION_EDUCATION -> PROBATIONARY;
            case FULL_MEMBER -> FULL_MEMBER;
        };
    }
}
