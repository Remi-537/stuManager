package com.kk.stumanager.modules.assess.entity;

import java.util.Map;
import java.util.Set;

/**
 * 测评方案状态机枚举（第 23 课）。
 *
 * 【总纲】方案的一生，严格单向：
 *   草稿(0) ──启用──> 启用(1) ──锁定──> 锁定(2)
 * 草稿：配权重/日期（可编辑）；
 * 启用：打分窗口期内开放打分（重评可 upsert），截止后可计算；
 * 锁定：结果冻结——禁止改分/重算（计算完成后的"封卷"动作）。
 *
 * 【与 AidFundStatus 同构】单向线性状态机用转移表（每个状态一个出边），
 * 对比 AidDifficultyStatus 有分支（通过/不通过）——形状 = 业务形状。
 */
public enum AssessSchemeStatus {

    DRAFT(0, "草稿"),
    ENABLED(1, "启用"),
    LOCKED(2, "锁定");

    private final int code;
    private final String text;

    AssessSchemeStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 静态工厂：状态码 → 枚举（未知码抛异常，防御式编程） */
    public static AssessSchemeStatus of(int code) {
        for (AssessSchemeStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的测评方案状态码: " + code);
    }

    /** 转移表：草稿→启用，启用→锁定；锁定是终态（锁定 = 封卷，不可逆） */
    private static final Map<AssessSchemeStatus, Set<AssessSchemeStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(ENABLED),
            ENABLED, Set.of(LOCKED),
            LOCKED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains，防空指针） */
    public boolean canTransitTo(AssessSchemeStatus target) {
        Set<AssessSchemeStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
