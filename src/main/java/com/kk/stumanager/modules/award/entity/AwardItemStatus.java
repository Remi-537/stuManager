package com.kk.stumanager.modules.award.entity;

import lombok.Getter;

import java.util.Map;
import java.util.Set;

/** 奖项状态机：草稿→申报中→审核中→已结束；任意非终态可取消。 */
@Getter
public enum AwardItemStatus {

    DRAFT(0, "草稿"),
    APPLYING(1, "申报中"),
    REVIEWING(2, "审核中"),
    FINISHED(3, "已结束"),
    CANCELED(9, "已取消");

    private final int code;
    private final String text;

    AwardItemStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    private static final Map<AwardItemStatus, Set<AwardItemStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(APPLYING, CANCELED),
            APPLYING, Set.of(REVIEWING, CANCELED),
            REVIEWING, Set.of(FINISHED, CANCELED),
            FINISHED, Set.of(),
            CANCELED, Set.of()
    );

    public boolean canTransitTo(AwardItemStatus target) {
        Set<AwardItemStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }

    public static AwardItemStatus of(int code) {
        for (AwardItemStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的奖项状态码: " + code);
    }

    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (AwardItemStatus status : values()) {
            if (status.code == code) {
                return status.text;
            }
        }
        return "未知";
    }
}
