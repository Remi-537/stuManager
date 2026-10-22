package com.kk.stumanager.modules.student.dto;

/** 组织架构导入模式。 */
public enum OrgImportMode {

    /** 编码已存在则报错（首次初始化最安全）。 */
    CREATE_ONLY,

    /** 编码已存在则跳过，仍复用已有记录作为下级父级。 */
    SKIP_EXISTING,

    /** 编码已存在则更新名称/排序/状态。 */
    UPSERT;

    public static OrgImportMode from(String raw) {
        if (raw == null || raw.isBlank()) return CREATE_ONLY;
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return CREATE_ONLY;
        }
    }
}
