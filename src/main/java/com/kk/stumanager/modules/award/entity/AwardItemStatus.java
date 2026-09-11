package com.kk.stumanager.modules.award.entity;

import java.util.Map;
import java.util.Set;

/**
 * 奖项状态机枚举（第 25 课）。
 *
 * 【总纲】一个奖项的一生，主干单向 + 一个"取消"岔路（第 44 课项 9 单级审核后）：
 *   草稿(0) ──发布──> 申报中(1) ──开始审核──> 审核中(3，沿用"学院复审中"码位)
 *        ──定名单──> 公示中(4) ──发文──> 已结束(5)
 *   申报中/学院审核中/学院复审中 ──取消──> 已取消(6)
 *
 * 【第 44 课项 9：两级审核合并为单级】码值全部保留（0~6 不动），但流程上
 *   "开始学院审核 + 开始学院复审" 两个动作合并为一个"开始审核"：申报中(1) 直跳复审中(3)。
 *   旧边 1→2、2→3 保留仅作历史数据兼容（库里停在 2 的奖项仍可推进到 3，见 lesson46 迁移脚本）。
 *
 * 【与 AssessSchemeStatus 对比】综测方案是纯线性（草稿→启用→锁定），
 * 本状态机多了"取消"这条旁路——**形状 = 业务形状**：奖项可能因故撤销，
 * 但已进入公示的（4）不再允许取消（名单已公开，撤销要走线下流程）。
 *
 * 【转移表用 Map.of 表达】每个状态一个出边集合；终态给空集合（不是不给键），
 * 这样 canTransitTo 永远能查到值，不用额外判 null 分支。
 */
public enum AwardItemStatus {

    DRAFT(0, "草稿"),
    APPLYING(1, "申报中"),
    FIRST_REVIEW(2, "初审中(历史)"),
    FINAL_REVIEW(3, "审核中"),
    PUBLICITY(4, "公示中"),
    FINISHED(5, "已结束"),
    CANCELED(6, "已取消");

    private final int code;
    private final String text;

    AwardItemStatus(int code, String text) {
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
    public static AwardItemStatus of(int code) {
        for (AwardItemStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的奖项状态码: " + code);
    }

    /** 转移表：主干单向流转 + 前三个业务态可取消；公示后不可取消。
     *  第 44 课项 9：APPLYING 新增直达 FINAL_REVIEW 的边（单级审核"开始审核"），旧边 1→2 保留兼容 */
    private static final Map<AwardItemStatus, Set<AwardItemStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(APPLYING),
            APPLYING, Set.of(FIRST_REVIEW, FINAL_REVIEW, CANCELED),
            FIRST_REVIEW, Set.of(FINAL_REVIEW, CANCELED),
            FINAL_REVIEW, Set.of(PUBLICITY, CANCELED),
            PUBLICITY, Set.of(FINISHED),
            FINISHED, Set.of(),
            CANCELED, Set.of()
    );

    /** 判断"当前状态能否流转到 target"（先判空再 contains，防空指针） */
    public boolean canTransitTo(AwardItemStatus target) {
        Set<AwardItemStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
