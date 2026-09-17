package com.kk.stumanager.modules.party.entity;

/**
 * 阶段状态枚举（第 49 课统一语义）：入党流程行 party_process.stage_status 的取值。
 *
 * 【为什么不是布尔】旧版只有 0进行中/1已完成 两态，"学生传完 → 教师审 → 书记推进"三段协作
 * 需要中间态：已提交待审(1) 让学生端变只读、让教师端出审核列表；打回则 1→0 回可编辑。
 * 状态流转全部走带期望值的 CAS UPDATE（影响行数 0 = 并发已改 → 400），杜绝双击连推两阶段。
 */
public enum PartyStageStatus {

    /** 进行中：学生可传/改材料，可"提交审核" */
    IN_PROGRESS(0, "进行中"),

    /** 已提交待审：学生端只读，教师逐条审核材料 */
    SUBMITTED(1, "已提交待审"),

    /** 已通过已推进：本阶段完成，下一阶段行已开出（审计数据不再改） */
    ADVANCED(2, "已通过已推进");

    private final int code;
    private final String text;

    PartyStageStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：状态码 → 枚举（未知码抛异常，防御式编程） */
    public static PartyStageStatus of(int code) {
        for (PartyStageStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的阶段状态: " + code);
    }

    /** 文案兜底：未知/为空返回"未知"（编码入库文案出库四件套之 textOf） */
    public static String textOf(Integer code) {
        if (code != null) {
            for (PartyStageStatus s : values()) {
                if (s.code == code) {
                    return s.text;
                }
            }
        }
        return "未知";
    }
}
