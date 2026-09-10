package com.kk.stumanager.modules.org.entity;

/**
 * 组织成员身份枚举（第 35 课）。
 *
 * 【口径一：身份不是角色】"我是计算机协会社长"是业务身份，存在 org_member.member_role；
 * "我能进哪些页面"才是系统角色（sys_role）。绝不能给每个社团建一个系统角色。
 *
 * 【口径二：只存 rank，不存称谓】部长 ≡ 负责人（同为部门正职），副主席 ≡ 副社长（同为副职）——
 * 称谓只是展示差异，权限判定只认 1/2/3；具体称谓需要时记在 org_member.remark 或由前端按组织语境展示。
 *
 * 【口径三：权限分正副】正职(1)与团委副书记(3)：编辑组织信息 + 成员管理 + 活动管理；
 * 副职(2)：能管本组织活动、看名单，不能改组织信息、不能增删成员（"能干活，不能动建制"）。
 *
 * 【口径四：正职可多人】学生会主席团 3 人——同一组织允许多行 member_role=1，不做唯一校验；
 * 一人负责几个部门 = 成员表多行（每行一个 unit）。
 */
public enum OrgMemberRole {

    /** 正职（学生会主席/部门部长或负责人/社团社长）：可多人；组织信息、成员、活动全能管 */
    LEADER(1, "负责人"),

    /** 副职（副部长/副主席/副社长）：管本组织活动 + 看名单；不能改组织信息、不能增删成员 */
    DEPUTY(2, "副职"),

    /** 团委副书记（学生，仅学生会使用）：按正职级对待；可兼任某部门负责人（成员表多行） */
    LEAGUE_DEPUTY(3, "团委副书记"),

    /** 干事 */
    STAFF(4, "干事"),

    /** 普通成员 */
    MEMBER(5, "成员");

    private final int code;
    private final String text;

    OrgMemberRole(int code, String text) {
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
     * @param code 身份码
     * @return 对应枚举
     */
    public static OrgMemberRole of(int code) {
        for (OrgMemberRole r : values()) {
            if (r.code == code) {
                return r;
            }
        }
        throw new IllegalArgumentException("未知的成员身份码: " + code);
    }

    /**
     * 码 → 展示文案；非法码返回"未知"。
     *
     * @param code 身份码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (OrgMemberRole r : values()) {
            if (r.code == code) {
                return r.text;
            }
        }
        return "未知";
    }
}
