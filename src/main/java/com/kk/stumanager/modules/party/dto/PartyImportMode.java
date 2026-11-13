package com.kk.stumanager.modules.party.dto;

/** 党员档案导入模式。 */
public enum PartyImportMode {

    /** 已有入党档案则报错（整批不提交）。 */
    CREATE_ONLY,

    /** 已有入党档案则跳过该行，其余正常新增。 */
    SKIP_EXISTING;

    public static PartyImportMode from(String raw) {
        if (raw == null || raw.isBlank()) return SKIP_EXISTING;
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SKIP_EXISTING;
        }
    }
}
