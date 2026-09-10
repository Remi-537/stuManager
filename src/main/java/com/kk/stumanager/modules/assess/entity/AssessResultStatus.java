package com.kk.stumanager.modules.assess.entity;

import java.util.Map;
import java.util.Set;

/**
 * 测评结果状态机枚举（第 23 课）。
 *
 * 【总纲】结果的一生：计算生成草稿 → 发布（学生可见）→ 公示（最终态）。
 *   草稿(0) ──发布──> 已发布(1) ──公示──> 已公示(2)
 * 学生查询本人结果时只返回 status>=1 的行（草稿 = 未定稿，不外露）。
 * 发布/公示是【方案级批量动作】——一次推进该方案下全部结果行。
 */
public enum AssessResultStatus {

    DRAFT(0, "草稿"),
    PUBLISHED(1, "已发布"),
    PUBLICIZED(2, "已公示");

    private final int code;
    private final String text;

    AssessResultStatus(int code, String text) {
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
    public static AssessResultStatus of(int code) {
        for (AssessResultStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的测评结果状态码: " + code);
    }

    /** 转移表：草稿→已发布→已公示；已公示是终态 */
    private static final Map<AssessResultStatus, Set<AssessResultStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(PUBLISHED),
            PUBLISHED, Set.of(PUBLICIZED),
            PUBLICIZED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains，防空指针） */
    public boolean canTransitTo(AssessResultStatus target) {
        Set<AssessResultStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
