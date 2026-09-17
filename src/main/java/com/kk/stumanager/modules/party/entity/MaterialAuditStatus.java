package com.kk.stumanager.modules.party.entity;

/**
 * 材料审核状态枚举（第 49 课）：party_dev_material.audit_status 的取值。
 *
 * 【打回联动】任何一条材料置 2(打回) → 所属阶段 stage_status 从 1(待审) 自动回 0(进行中)，
 * 学生恢复可改可重传，改完重新提交——审核意见必填，告诉学生"改什么"。
 */
public enum MaterialAuditStatus {

    /** 待审核：新上传/编辑后归零 */
    PENDING(0, "待审核"),

    /** 已通过：计入阶段完成度，材料对学生端锁定 */
    PASSED(1, "已通过"),

    /** 已打回：带审核意见，学生修改后可重新提交 */
    REJECTED(2, "已打回");

    private final int code;
    private final String text;

    MaterialAuditStatus(int code, String text) {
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
    public static MaterialAuditStatus of(int code) {
        for (MaterialAuditStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的材料审核状态: " + code);
    }

    /** 文案兜底：未知/为空返回"未知"（编码入库文案出库四件套之 textOf） */
    public static String textOf(Integer code) {
        if (code != null) {
            for (MaterialAuditStatus s : values()) {
                if (s.code == code) {
                    return s.text;
                }
            }
        }
        return "未知";
    }
}
