package com.kk.stumanager.modules.disc.entity;

import java.util.Map;
import java.util.Set;

public enum DiscRemoveStatus {

    PENDING(0, "待审批"),
    APPROVED(1, "已批准"),
    REJECTED(2, "已驳回");

    private final int code;
    private final String text;

    DiscRemoveStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static DiscRemoveStatus of(int code) {
        for (DiscRemoveStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的解除申请状态码: " + code);
    }

    private static final Map<DiscRemoveStatus, Set<DiscRemoveStatus>> ALLOWED = Map.of(
            PENDING, Set.of(APPROVED, REJECTED),
            APPROVED, Set.of(),
            REJECTED, Set.of()
    );

    public boolean canTransitTo(DiscRemoveStatus target) {
        Set<DiscRemoveStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
