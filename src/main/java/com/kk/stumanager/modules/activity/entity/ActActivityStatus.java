package com.kk.stumanager.modules.activity.entity;

import java.util.Map;
import java.util.Set;

/**
 * 活动状态机枚举（第 32 课）。
 *
 * 【总纲 · 先画业务流转图，再写代码】
 *   活动的一生：
 *     草稿 ──发布──▶ 报名中 ──截止/手动──▶ 报名结束 ──开始时间到──▶ 进行中 ──结束时间到──▶ 已结束
 *       │              │                    │                    │
 *       └──────────────┴────────────────────┴────────────────────┴──▶ 已取消（任意非终态都能取消）
 *
 * 【与资助/请假状态机的同与不同】
 *   同：都是"枚举 + 转移表"——code 存库、text 展示、ALLOWED 声明合法流转；
 *   不同：本状态机是【主干单向 + 一个旁路出口】。主干只能前进（不能从"进行中"退回"报名中"），
 *        但除了"已结束/已取消"两个终态，其余状态都可以一步跳到"已取消"。
 *   体会：转移表的形状 = 业务的形状。先把图画出来，表就自然写出来了。
 *
 * 【本课只实现前两步】
 *   publish（草稿→报名中）由你来实现；取消（→已取消）已在 Service 写好。
 *   "报名结束 / 进行中 / 已结束"这三步需要定时任务（参考第 15 课违纪期满定时提醒），
 *   转移表里已经声明好，后续加一个 @Scheduled 定时推进即可，不用改本类。
 */
public enum ActActivityStatus {

    // ── 六个状态常量（每个常量 = 本类的一个单例对象）─────────────────
    // 草稿：刚建好，只有管理者看得见，学生列表里不出现
    DRAFT(0, "草稿"),
    // 报名中：已发布，学生在报名截止前可见可报名（这是"学生能看到的第一个状态"）
    OPEN(1, "报名中"),
    // 报名结束：报名通道关闭，活动还没开始（等开始时间）
    /** L-01：当前不可达（无定时任务/接口推进）—— 保留为扩展位 */
    SIGNUP_CLOSED(2, "报名结束"),
    // 进行中：活动已开始，尚未结束
    /** L-01：当前不可达（无定时任务/接口推进）—— 保留为扩展位 */
    ONGOING(3, "进行中"),
    // 已结束：终态，归档只读
    /** L-01：当前不可达（无定时任务/接口推进）—— 保留为扩展位 */
    FINISHED(4, "已结束"),
    // 已取消：终态，活动不再举行（保留数据，便于查看历史与通知已报名学生）
    CANCELED(5, "已取消");

    // ── 两个字段（final：枚举常量天然是"只读配置"）──────────────────
    // code：入库的 TINYINT 码
    private final int code;
    // text：给前端展示的文案（"编码入库、文案出库"）
    private final String text;

    // ── 构造器（枚举构造器只能私有，它只被上面 6 个常量各调用一次）────
    ActActivityStatus(int code, String text) {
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
     * 数据库读出的数字 → 枚举。
     *
     * <p>用法：Service 里拿到 {@code activity.getStatus() == 1}，先 {@code of(1)} 翻译回枚举，
     * 再用 {@code ==} 比较（类型安全，不会把 1 和别的数字搞混）。
     *
     * @param code 状态码
     * @return 对应枚举
     * @throws IllegalArgumentException 库里出现非法状态码（数据坏了要立刻暴露，不要返回 null 埋雷）
     */
    public static ActActivityStatus of(int code) {
        for (ActActivityStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的活动状态码: " + code);
    }

    /**
     * 码 → 展示文案（VO 组装用；非法码返回"未知"，列表页不因一条脏数据整体 500）。
     *
     * @param code 状态码
     * @return 中文文案
     */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (ActActivityStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    // ── 转移表 ALLOWED：状态机的"宪法"，声明谁可以走到谁 ─────────────
    // Map.of 创建不可变 Map（规则定义后改不了，并发安全、防手滑）。
    private static final Map<ActActivityStatus, Set<ActActivityStatus>> ALLOWED = Map.of(
            // 草稿 → 报名中（发布）/ 已取消
            DRAFT, Set.of(OPEN, CANCELED),
            // 报名中 → 报名结束（截止或手动关闭）/ 已取消
            OPEN, Set.of(SIGNUP_CLOSED, CANCELED),
            // 报名结束 → 进行中（开始时间到）/ 已取消
            SIGNUP_CLOSED, Set.of(ONGOING, CANCELED),
            // 进行中 → 已结束（结束时间到）/ 已取消（活动提前中止）
            ONGOING, Set.of(FINISHED, CANCELED),
            // 已结束：终态，没有出边
            FINISHED, Set.of(),
            // 已取消：终态，没有出边（取消后不可恢复，要重办就新建一个活动）
            CANCELED, Set.of()
    );

    /**
     * 判断"当前状态能否流转到 target"。
     *
     * <p>所有状态变更动作（发布/关闭报名/开始/结束/取消）都必须先问它——
     * 非法流转在这里统一被拦，而不是散落成一堆 if-else（规则集中，改规则只改转移表）。
     *
     * @param target 目标状态
     * @return true = 允许流转
     */
    public boolean canTransitTo(ActActivityStatus target) {
        Set<ActActivityStatus> allowed = ALLOWED.get(this);
        // 先判空再 contains：没配出边等价于"不允许走"
        return allowed != null && allowed.contains(target);
    }

    /** 是否终态（已结束/已取消）：终态活动不允许再编辑、不允许报名 */
    public boolean isFinal() {
        return this == FINISHED || this == CANCELED;
    }
}