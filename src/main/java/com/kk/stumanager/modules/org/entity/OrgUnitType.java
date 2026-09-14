package com.kk.stumanager.modules.org.entity;

/**
 * 组织类型枚举（第 35 课）。
 *
 * 【知识点：一张表两种类型】社团与学生会在 org_unit 里共用一张表，靠 unit_type 区分——
 * 成员管理、活动关联、权限判定只写一套；学生会→部门的层级由 parent_id 自关联表达
 * （与第 25 课 award_item「一张表多类型」是同一个取舍）。
 */
public enum OrgUnitType {

    /** 社团：兴趣/专业类学生团体，挂靠学院，通常有指导老师 */
    CLUB(1, "社团"),

    /** 学生会：含其下属部门（部门也是本类型，用 parent_id 挂在学生会下） */
    STUDENT_UNION(2, "学生会"),

    /** 团委（学院团委）：第 47 课新增——学生工作的"顶线"，下辖组织部等部门；与学生会平级两类组织 */
    LEAGUE(3, "团委");

    private final int code;
    private final String text;

    OrgUnitType(int code, String text) {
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
     * 数据库读出的数字 → 枚举；非法码立刻抛异常（数据坏了要暴露，不要返回 null 埋雷）。
     *
     * @param code 类型码
     * @return 对应枚举
     */
    public static OrgUnitType of(int code) {
        for (OrgUnitType t : values()) {
            if (t.code == code) {
                return t;
            }
        }
        throw new IllegalArgumentException("未知的组织类型码: " + code);
    }

    /**
     * 码 → 展示文案（编码入库、文案出库；非法码返回"未知"，列表页不因一条脏数据整体 500）。
     *
     * @param code 类型码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (OrgUnitType t : values()) {
            if (t.code == code) {
                return t.text;
            }
        }
        return "未知";
    }
}
