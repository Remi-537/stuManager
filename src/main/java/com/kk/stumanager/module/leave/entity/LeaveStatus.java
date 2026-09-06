package com.kk.stumanager.module.leave.entity;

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

    DRAFT(0, "草稿"),
    PENDING_COUNSELOR(1, "待辅导员审批"),
    PENDING_SECRETARY(2, "待书记审批"),
    APPROVED(3, "已批准"),
    REJECTED(4, "已驳回"),
    RETURNED(5, "已销假"),
    OVERDUE(6, "超期未销假"),
    CANCELED(7, "已撤销");

    private final int code;
    private final String text;

    // 枚举的构造器默认 private（不用写修饰符）：它只在上面 8 个常量创建时被调用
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
     * 说明：Map.of 最多 10 个键值对（这里 8 个键），返回的是不可变 Map——规则定义后不允许改。
     */
    private static final Map<LeaveStatus, Set<LeaveStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(PENDING_COUNSELOR),                                        // 提交申请
            PENDING_COUNSELOR, Set.of(PENDING_SECRETARY, APPROVED, REJECTED, CANCELED), // 辅导员审批/驳回/学生撤销
            PENDING_SECRETARY, Set.of(APPROVED, REJECTED, CANCELED),                 // 书记审批/驳回/学生撤销
            APPROVED, Set.of(RETURNED, OVERDUE),                                     // 销假/超期未销假
            REJECTED, Set.of(),                                                      // 终态
            RETURNED, Set.of(),                                                      // 终态
            OVERDUE, Set.of(),                                                       // 终态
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
