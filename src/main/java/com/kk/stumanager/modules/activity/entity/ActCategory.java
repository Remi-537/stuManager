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

    /** 文体艺术：文艺演出、体育竞赛、艺术展演等 */
    SPORTS(1, "文体艺术"),
    /** 学术创新：学术讲座、学科竞赛、科研训练、创新创业等 */
    ACADEMIC(2, "学术创新"),
    /** 实习创业：实习实践、创业项目、生涯规划等 */
    INTERNSHIP(3, "实习创业"),
    /** 道德修养：思想品德、文明礼仪、诚信教育等 */
    MORAL(4, "道德修养"),
    /** 技能培训：职业技能、通用技能、办公技能培训等 */
    SKILL(5, "技能培训"),
    /** 身心发展：心理健康、体育锻炼、素质拓展等 */
    WELLNESS(6, "身心发展"),
    /** 社会工作：社会服务、社会调查、公益劳动等 */
    SOCIAL_WORK(7, "社会工作"),
    /** 志愿服务：志愿活动、公益服务等 */
    VOLUNTEER(8, "志愿服务"),
    /** 其它 */
    OTHER(9, "其它");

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
