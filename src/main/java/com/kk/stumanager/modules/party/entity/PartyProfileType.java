package com.kk.stumanager.modules.party.entity;

/**
 * 档案类型枚举（语义重排）。
 * 【枚举选择标准】类型只有三类、固定且参与逻辑判断 → 枚举（复习）。
 *
 * 【档案类型 ≠ 党员身份】1 表示"入党流程档案"——真实身份（积极分子/预备党员/正式党员…）
 * 由流程进度推导（PartyDerivedIdentity），profile_type 只是"这条档案走不走入党流程"的分野；
 * 这正是"当前阶段与档案身份各写各的、互相打架"历史 bug 的根治：身份不再落库，只推导。
 */
public enum PartyProfileType {

    /** 入党流程档案：带 party_process 时间线与 party_dev_material 材料 */
    MEMBER(1, "入党流程"),

    /**
     * 预备党员（已废弃）：身份由流程阶段推导，新档案禁用，仅存量数据兼容翻译用。
     */
    @Deprecated
    PROBATIONARY(2, "预备党员"),

    /** 团员档案：无流程行、无材料 */
    ;

    private final int code;
    private final String text;

    PartyProfileType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 判断类型编码是否为历史预备党员档案。 */
    public static boolean isLegacyProbationary(Integer code) {
        return code != null && code == PROBATIONARY.code;
    }

    /** 静态工厂：类型码 → 枚举（未知码抛异常，防御式编程） */
    public static PartyProfileType of(int code) {
        for (PartyProfileType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的档案类型: " + code);
    }

    /** 文案兜底：未知/为空返回"未知"（编码入库文案出库四件套之 textOf，VO 翻译专用） */
    public static String textOf(Integer code) {
        if (code != null) {
            for (PartyProfileType t : values()) {
                if (t.code == code) {
                    return t.text;
                }
            }
        }
        return "未知";
    }
}
