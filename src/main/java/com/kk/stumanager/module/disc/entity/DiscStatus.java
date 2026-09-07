package com.kk.stumanager.module.disc.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.Set;

/**
 * 处分决定状态机枚举（第 13 课：子状态机）。
 *
 * 【知识点①】什么是"子状态机"？
 *   违纪事件的完整生命周期是：登记 → 决定 → 生效 →（申诉）→（解除），
 *   其中【处分决定】自己又有一段生命周期：决定中 → 已生效 → 已解除。
 *   "大流程里的小流程"就是子状态机——用独立的枚举 + 转移表管理，职责单一、规则集中。
 *
 * 【知识点②】转移表 = 状态机的"宪法"：
 *   ALLOWED 声明"从哪个状态能走到哪些状态"，canTransitTo() 校验合法性，
 *   所有非法流转（比如"决定中直接跳到已解除"）在代码层就被拦下——与 LeaveStatus（第 11 课）同构。
 *
 * 【知识点③】Map.of 的限制（容易踩）：
 *   Map.of 最多 10 个键值对（本类 3 个键，够用）；它返回【不可变 Map】——
 *   规则定义后不允许任何代码偷偷修改，多线程下也天然安全（不可变 = 无竞争）。
 */
@Getter
public enum DiscStatus {

    DRAFT(0, "决定中"),
    EFFECTIVE(1, "已生效"),
    REMOVED(2, "已解除");   // 第 14 课：期满申请解除

    private final int code;
    private final String text;

    DiscStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    /** 静态工厂：状态码 → 枚举（未知码抛异常，防御式编程） */
    public static DiscStatus of(int code) {
        for (DiscStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的处分状态码: " + code);
    }

    /**
     * 状态转移表：
     *   决定中(0) --告知生效--> 已生效(1) --申请解除--> 已解除(2)（第 14 课）
     * 已生效/已解除是终态（本讲内），第 14 课给 REMOVED 加上游。
     */
    private static final Map<DiscStatus, Set<DiscStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(EFFECTIVE),
            EFFECTIVE, Set.of(REMOVED),
            REMOVED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains，防御式编程） */
    public boolean canTransitTo(DiscStatus target) {
        Set<DiscStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
