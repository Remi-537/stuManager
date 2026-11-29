package com.kk.stumanager.modules.pu.entity;

/** PU 截图中的九类积分，类别码与综测映射表保持一致。 */
public enum PuCategory {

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

    PuCategory(int code, String text) {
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
    public static PuCategory of(int code) {
        for (PuCategory c : values()) {
            if (c.code == code) {
                return c;
            }
        }
        throw new IllegalArgumentException("未知的PU 类别码: " + code);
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
        for (PuCategory c : values()) {
            if (c.code == code) {
                return c.text;
            }
        }
        return "未知";
    }
}
