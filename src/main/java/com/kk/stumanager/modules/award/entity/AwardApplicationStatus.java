package com.kk.stumanager.modules.award.entity;

import java.util.Map;
import java.util.Set;

/**
 * 申请状态机枚举（第 25 课）。
 *
 * 【总纲】一份申请的一生（两级审核 + 名额竞争）：
 *   待审核(0) ──学院通过──> 学院通过(1) ──复审通过──> 复审通过(3) ──定名单──> 已获奖(5)
 *        │                        │                              └──名额落选──> 未获奖(6)
 *        └──学院驳回──> 学院驳回(2)   └──复审驳回──> 复审驳回(4)
 *
 * 【与请假/资助的审批流对比】请假是"一级或二级通过即生效"（线性 next）；
 * 评奖是**两级都要过**（0→1→3 必须两步），且最后一步不是"通过"而是"名额竞争"——
 * 复审通过只是进入候选池，能不能获奖取决于本项目里排名是否进前 quota。
 * 所以 5/6 两个状态由 Service 的"定名单"动作写入，不由审核动作写入。
 *
 * 【驳回是终态】驳回后不能"改判通过"——要重新申请（新建一条）。
 * 这样审计线干净：每条申请的状态只往前走，不会来回跳。
 */
public enum AwardApplicationStatus {

    PENDING(0, "待审核"),
    FIRST_PASS(1, "学院通过"),
    FIRST_REJECT(2, "学院驳回"),
    FINAL_PASS(3, "复审通过"),
    FINAL_REJECT(4, "复审驳回"),
    AWARDED(5, "已获奖"),
    NOT_AWARDED(6, "未获奖");

    private final int code;
    private final String text;

    AwardApplicationStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static AwardApplicationStatus of(int code) {
        for (AwardApplicationStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的申请状态码: " + code);
    }

    /** 转移表：两级审核各有"通过/驳回"两条出边；终态给空集合 */
    private static final Map<AwardApplicationStatus, Set<AwardApplicationStatus>> ALLOWED = Map.of(
            PENDING, Set.of(FIRST_PASS, FIRST_REJECT),
            FIRST_PASS, Set.of(FINAL_PASS, FINAL_REJECT),
            FIRST_REJECT, Set.of(),
            FINAL_PASS, Set.of(AWARDED, NOT_AWARDED),
            FINAL_REJECT, Set.of(),
            AWARDED, Set.of(),
            NOT_AWARDED, Set.of()
    );

    public boolean canTransitTo(AwardApplicationStatus target) {
        Set<AwardApplicationStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
