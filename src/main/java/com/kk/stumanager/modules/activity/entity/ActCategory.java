package com.kk.stumanager.modules.activity.entity;

/**
 * 活动类别枚举（第 32 课）。
 *
 * 【知识点：为什么类别用枚举、而资助项目类型用字典？】
 *   字典（sys_dict_data）适合"运营可改"的数据：资助类型以后可能加"勤工助学"，
 *   不改代码、后台配一条就行；
 *   枚举适合"与代码逻辑绑定"的数据：活动类别会参与页面分组统计、前端图标映射，
 *   改它意味着要动代码，那就用枚举把取值钉死在类型层面（编译期就能查错）。
 *   判断口诀：**会变的用字典，不会变/与逻辑耦合的用枚举。**
 */
public enum ActCategory {

    /** 文体活动：运动会、文艺演出等 */
    SPORTS(1, "文体"),
    /** 学术活动：讲座、竞赛、科研训练等 */
    ACADEMIC(2, "学术"),
    /** 志愿活动：志愿服务、公益劳动等 */
    VOLUNTEER(3, "志愿"),
    /** 社团活动：社团招新、社团日常等 */
    CLUB(4, "社团"),
    /** 其他 */
    OTHER(5, "其他");

    /** 入库码 */
    private final int code;
    /** 展示文案 */
    private final String text;

    ActCategory(int code, String text) {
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
     * @param code 类别码
     * @return 对应枚举
     * @throws IllegalArgumentException 非法类别码
     */
    public static ActCategory of(int code) {
        for (ActCategory c : values()) {
            if (c.code == code) {
                return c;
            }
        }
        throw new IllegalArgumentException("未知的活动类别码: " + code);
    }

    /**
     * 码 → 展示文案（VO 组装用；非法码返回"未知"，列表页不因一条脏数据整体 500）。
     *
     * @param code 类别码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (ActCategory c : values()) {
            if (c.code == code) {
                return c.text;
            }
        }
        return "未知";
    }
}
