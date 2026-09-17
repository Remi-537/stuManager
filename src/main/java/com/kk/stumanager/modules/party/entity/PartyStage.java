package com.kk.stumanager.modules.party.entity;

/**
 * 入党五阶段枚举（第 49 课重定义）。
 *
 * 【线性长状态机】入党流程只能逐级前进：入党申请(1)→积极分子确定培养(2)→发展对象确定考察(3)
 * →预备党员接收(4)→预备教育考察转正(5)→正式党员(6，终态)。
 * 纯线性推进用 next()（code+1 再 of 一次），不需要分支转移表 Map——
 * 对比资助模块 AidFundStatus：有分支（通过/不通过）才用 ALLOWED 转移表。
 *
 * 【阶段 ≠ 身份】阶段是流程进度（1~6），档案身份由「阶段+阶段状态」推导（见 PartyDerivedIdentity）；
 * 旧版把"预备党员/正式党员"当阶段名是身份语义混进流程语义的历史遗留，文案已全部改为规程名。
 * 【存量迁移】旧 4(预备党员)→5、旧 5(正式党员)→6 由主线程 lesson49 SQL 完成，
 * 所以库里可能残留 stage=6 的流程行——6 是终态，advance 不再推进它，推导直接给"正式党员"。
 */
public enum PartyStage {

    APPLICANT(1, "入党申请"),
    ACTIVE_DEVELOP(2, "入党积极分子的确定和培养教育"),
    TARGET_CONFIRM(3, "发展对象的确定和考察"),
    PROBATION_ACCEPT(4, "预备党员的接收"),
    PROBATION_EDUCATION(5, "预备党员的教育考察和转正"),
    FULL_MEMBER(6, "正式党员");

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

    /** 文案兜底：未知/为空返回"未知"（编码入库文案出库四件套之 textOf，VO 翻译专用） */
    public static String textOf(Integer code) {
        if (code != null) {
            for (PartyStage s : values()) {
                if (s.code == code) {
                    return s.text;
                }
            }
        }
        return "未知";
    }

    /**
     * 下一阶段；code≥5（转正完成）返回 null——Service 拿 null 就知"流程毕业"。
     * 注意：5(转正) 完成即终态，阶段 6 只是存量数据的终态标记，推进时不再开新行。
     */
    public PartyStage next() {
        if (code >= PROBATION_EDUCATION.code) {
            return null;
        }
        return PartyStage.of(code + 1);
    }
}
