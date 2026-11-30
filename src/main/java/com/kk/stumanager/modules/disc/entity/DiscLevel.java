package com.kk.stumanager.modules.disc.entity;

import java.util.Arrays;

/**
 * 处分级别枚举（枚举进阶再实战）。
 *
 * 【设计说明①】为什么这里用枚举而不是数据字典？
 *   - 数据字典（sys_dict_data）适合"业务上要变、要配置"的选项（请假类型、性别……）；
 *   - 处分级别是《普通高等学校学生管理规定》里的法定五级，几年不变，
 *     且代码里要按级别做逻辑判断（如"记过以上不得评优"）——枚举类型安全、可携带行为，更合适。
 *   选择标准一句话：**经常变的用字典，固定且要参与逻辑判断的用枚举**（论文"设计决策"素材）。
 *
 * 【设计说明②】枚举的本质（复习 LeaveStatus）：
 *   每个枚举值都是本类的一个单例对象，可以带字段（code/text）、构造器、静态方法。
 *   code 存库（TINYINT 列），text 展示给前端——"编码入库、文案出库"。
 *
 * 【设计说明③】of() 静态工厂的查找方式：
 *   本类用 Arrays.stream(values()) 的流式写法； LeaveStatus 用 for-each 写法——
 *   两种写法等价，放在一起对比学习 Stream API 的 filter/findFirst（练手内容）。
 */
public enum DiscLevel {

    NONE(0, "无"),
    WARNING(1, "警告"),
    SERIOUS_WARNING(2, "严重警告"),
    DEMERIT(3, "记过"),
    PROBATION(4, "留校察看"),
    EXPULSION(5, "开除学籍");

    private final int code;
    private final String text;

    /** 枚举构造器默认 private；0 表示仅记录违纪、不予处分，其余为实际处分级别。 */
    DiscLevel(int code, String text) {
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
     * 静态工厂：数据库里的级别码 → 枚举。
     * 未知码 = 数据坏了，立刻抛异常暴露（防御式编程），而不是静默返回 null。
     *
     * 【设计说明④】Stream 一行式查找：
     *   Arrays.stream(values())           把枚举数组变成流
     *   .filter(l -> l.code == code)      过滤出 code 匹配的枚举
     *   .findFirst()                      取第一个（返回 Optional）
     *   .orElseThrow(() -> ...)           没有就抛异常
     * Optional 的 orElseThrow 是"拿不到就炸"的标准写法，替代"if (x == null) 抛异常"。
     */
    public static DiscLevel of(int code) {
        return Arrays.stream(values())
                .filter(l -> l.code == code)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未知的处分级别: " + code));
    }
}
