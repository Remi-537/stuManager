package com.kk.stumanager.modules.leave.entity;

import java.util.Map;
import java.util.Set;

/**
 * 请假状态机枚举（第 11 课：Java 枚举进阶）。
 *
 * 本课知识点：
 * 1. 枚举不是普通常量列表——每个枚举值都是本类的一个"单例对象"，可以带字段、构造器、方法；
 * 2. code 入库（TINYINT 列存 0~7），text 给前端展示——"编码入库、文案出库"原则；
 * 3. of(int)：静态工厂，把数据库读出来的数字翻译回枚举；
 * 4. ALLOWED 转移表：Map<LeaveStatus, Set<LeaveStatus>>，声明"从哪个状态能走到哪些状态"，
 *    canTransitTo() 校验流转是否合法——状态机的核心，非法流转在代码层就被拦住。
 */
public enum LeaveStatus {

    /** L-01：当前不可达（apply 直接落 PENDING）—— 保留为扩展位，勿静默删除，避免历史脏数据 of() 抛错 */
    DRAFT(0, "草稿"),
    /**
     * 审批中（第 57 课：由"待辅导员审批"改为"审批中"）。
     *
     * 走到第几级不再由状态码表达，而是由 leave_apply.current_level 表达：
     *   状态机管"结论"（审批中 / 已批准 / 已驳回 / 已撤销），级别管"走到第几步"。
     * 这样层级数可以任意配置，不必为每一级新增一个状态码。
     */
    PENDING(1, "审批中"),
    APPROVED(3, "已批准"),
    REJECTED(4, "已驳回"),
    CANCELED(7, "已撤销");

    private final int code;
    private final String text;

    // 枚举的构造器默认 private（不用写修饰符）：它只在上面 6 个常量创建时被调用
    LeaveStatus(int code, String text) {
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
     * 静态工厂：数据库里的状态码 → 枚举。
     * 未知状态码 = 数据坏了，立刻抛异常暴露，而不是静默返回 null 埋雷。
     */
    public static LeaveStatus of(int code) {
        for (LeaveStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的请假状态码: " + code);
    }

    /**
     * 状态转移表：声明"从哪个状态能走到哪些状态"。
     * 状态机的规则集中在这一张表里——改业务规则只改这里，Service 不用翻 if-else。
     *
     * 说明：Map.of 最多 10 个键值对，返回的是不可变 Map——规则定义后不允许改。
     * 第 29 课整改：移除销假（RETURNED/OVERDUE），已批准即为终态。
     * 第 57 课：多层级流程下，升级到下一级**不是状态转移**（仍是"审批中"），
     *          只是 current_level +1；因此表里没有 PENDING → PENDING 这一项。
     */
    private static final Map<LeaveStatus, Set<LeaveStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(PENDING),                                                  // 提交申请
            PENDING, Set.of(APPROVED, REJECTED, CANCELED),                           // 任一级审批/驳回/学生撤销
            APPROVED, Set.of(),                                                      // 终态
            REJECTED, Set.of(),                                                      // 终态
            CANCELED, Set.of()                                                       // 终态
    );

    /**
     * 判断"当前状态能否流转到 target"。
     * ALLOWED.get(this) 对没配转移的状态返回 null，先判空（防御式编程）。
     */
    public boolean canTransitTo(LeaveStatus target) {
        Set<LeaveStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
