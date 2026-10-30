package com.kk.stumanager.modules.employment.entity;

import java.util.Map;

/**
 * 就业去向类型（第 83 课）。
 *
 * <pre>
 *   1 升学：录取院校/专业
 *   2 入伍：备注记录批次/军种
 *   3 已就业：单位/岗位/单位性质 + 纸质协议申请与盖章流程
 *   4 考公：单位/岗位
 *   5 未就业：备注
 * </pre>
 */
public enum EmploymentAgreementType {

    STUDY(1, "升学"),
    ENLIST(2, "入伍"),
    EMPLOYED(3, "已就业"),
    CIVIL_SERVICE(4, "考公"),
    UNEMPLOYED(5, "未就业");

    private static final Map<String, EmploymentAgreementType> BY_TEXT = Map.of(
            "升学", STUDY,
            "入伍", ENLIST,
            "已就业", EMPLOYED,
            "就业", EMPLOYED,
            "考公", CIVIL_SERVICE,
            "未就业", UNEMPLOYED,
            "待就业", UNEMPLOYED,
            "其他", UNEMPLOYED
    );

    private final int code;
    private final String text;

    EmploymentAgreementType(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 是否是「已就业」：只有该类型才走纸质协议/网签流程与个体工商户统计 */
    public boolean isEmployed() {
        return this == EMPLOYED;
    }

    public static EmploymentAgreementType of(int code) {
        for (EmploymentAgreementType t : values()) {
            if (t.code == code) return t;
        }
        throw new IllegalArgumentException("未知的去向类型码: " + code);
    }

    /** 文本 → 枚举（导入用；未知返回 null，由调用方决定兜底） */
    public static EmploymentAgreementType ofText(String text) {
        return text == null ? null : BY_TEXT.get(text.trim());
    }

    /** 编码→文案 空安全翻译（项目「枚举四件套」口径）：查不到返回「未知」，绝不返回 null 让前端标签空白 */
    public static String textOf(Integer code) {
        for (EmploymentAgreementType t : values()) {
            if (code != null && t.code == code) return t.text;
        }
        return "未知";
    }
}
