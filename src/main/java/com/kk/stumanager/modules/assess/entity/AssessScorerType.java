package com.kk.stumanager.modules.assess.entity;

/**
 * 评分人类型枚举（第 23 课）。
 * 三类评分人：学生自评 / 班级评议 / 辅导员评分（架构文档 11.3）。
 * 指标得分 = 该指标下已存在评分的算术平均（缺的角色不计入平均）。
 */
public enum AssessScorerType {

    SELF(1, "自评"),
    CLASS(2, "班评"),
    COUNSELOR(3, "辅导员评");

    private final int code;
    private final String text;

    AssessScorerType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：类型码 → 枚举（未知码抛异常，防御式编程） */
    public static AssessScorerType of(int code) {
        for (AssessScorerType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的评分人类型码: " + code);
    }
}
