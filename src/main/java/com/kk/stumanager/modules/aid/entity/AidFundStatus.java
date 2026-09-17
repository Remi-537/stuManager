package com.kk.stumanager.modules.aid.entity;

import java.util.Map;
import java.util.Set;

/**
 * 资助项目状态机枚举（第 16 课：资助工作模块的第一个工程文件）。
 *
 * 【总纲 · 先建立全局认知】
 *   资助项目的一生只有四个状态，且严格单向流转：
 *     草稿 → 报名中 → 评审中 → 已结束
 *   管理员建好项目是"草稿"；发布后学生才能看到并申请（报名中）；
 *   过了截止日期进入评审（评审中）；评审完成、名单确定后结束（已结束）。
 *
 * 【本类与请假/违纪模块状态机的同与不同】
 *   同：都是"枚举 + 转移表"结构——code 存库、text 展示、ALLOWED 声明合法流转；
 *   不同：本项目状态机是【单向线性】（只能往前走，不能回退），
 *        所以转移表里每个状态只有一个出边；请假/违纪有分支（同意/驳回），出边不止一个。
 *   体会：转移表的形状 = 业务的形状，先画业务流转图再写代码。
 */
public enum AidFundStatus {

    // ── 四个状态常量（每个常量 = 本类的一个单例对象）─────────────────
    // 草稿：项目刚建好，只有管理员看得见，学生不可申请
    DRAFT(0, "草稿"),
    // 报名中：已发布，学生在申请窗口期内可见可申请
    OPEN(1, "报名中"),
    // 评审中：已过截止日期，不再接受新申请，进入多级评审
    REVIEWING(2, "评审中"),
    // 已结束：评审完成、结果确定，项目归档（历史数据只读）
    FINISHED(3, "已结束");

    // ── 两个字段（final = 创建后不可变，枚举常量天然是"只读配置"）──────
    // code：入库的 TINYINT 码（数据库列存数字，占空间小、可比较）
    private final int code;
    // text：展示给前端的文案（"编码入库、文案出库"的出库那一半）
    private final String text;

    // ── 构造器（默认 private，Java 规定枚举构造器只能私有）────────────
    // 它只被上面 4 个常量声明时调用各一次——你永远无法 new 出第五个状态，
    // 这就是"有限状态"在类型层面的保证（枚举比 static final int 强的地方）。
    AidFundStatus(int code, String text) {
        // this.code 是字段，等号右边的 code 是入参（同名靠 this 区分）
        this.code = code;
        this.text = text;
    }

    // ── 两个 getter（只读访问，没有 setter——状态定义不允许改）────────
    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    // ── 静态工厂 of()：数据库读出的数字 → 枚举 ─────────────────────
    // 什么时候用：Service 从表里拿到 status=2，要判断"是不是评审中"，
    // 先 of(2) 翻译回枚举，再用 == 比较（类型安全的比较，不会把 2 和别的数字搞混）。
    public static AidFundStatus of(int code) {
        // values()：编译器自动生成的"全部常量数组"，for-each 逐个比对
        for (AidFundStatus s : values()) {
            // 找到匹配的 code 就返回
            if (s.code == code) {
                return s;
            }
        }
        // 走到这说明库里出现了非法状态码（数据坏了）——立刻抛异常暴露，
        // 而不是返回 null 埋雷（防御式编程，全项目同款写法）
        throw new IllegalArgumentException("未知的资助项目状态码: " + code);
    }

    /**
     * 状态码 → 展示文案（列表翻译专用，M-25）。
     * 与 of() 的区别：null 或未知脏码一律返回"未知"，**绝不抛异常**——
     * 分页翻译遇到一条脏数据不能让整页 500。
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (AidFundStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    // ── 转移表 ALLOWED：状态机的"宪法"，声明谁可以走到谁 ─────────────
    // Map.of：创建【不可变】Map——规则定义后任何代码都改不了（并发安全、防手滑）；
    // 注意 Map.of 最多 10 个键值对，本类 4 个键，够用（第 11 课讲过这个限制）。
    private static final Map<AidFundStatus, Set<AidFundStatus>> ALLOWED = Map.of(
            // 草稿 → 报名中：发布项目（Service 校验申请窗口日期合法后才允许走这一步）
            DRAFT, Set.of(OPEN),
            // 报名中 → 评审中：截止后开始评审（时间到了才能走，否则报错）
            OPEN, Set.of(REVIEWING),
            // 评审中 → 已结束：结果确定后归档
            REVIEWING, Set.of(FINISHED),
            // 已结束：终态，没有任何出边——走到头了
            FINISHED, Set.of()
    );

    // ── canTransitTo：判断"当前状态能否流转到 target" ───────────────
    // 所有状态变更动作（发布/开始评审/结束）都必须先问它——非法流转在这里被拦，
    // 而不是散落在 Service 的 if-else 里（规则集中，改规则只改转移表）。
    public boolean canTransitTo(AidFundStatus target) {
        // ALLOWED.get(this)：查当前状态的出边集合；没配过的状态返回 null
        Set<AidFundStatus> allowed = ALLOWED.get(this);
        // 先判空再 contains（防空指针，防御式编程）；
        // allowed 是 null 时短路返回 false——"没配出边"等价于"不允许走"
        return allowed != null && allowed.contains(target);
    }
}
