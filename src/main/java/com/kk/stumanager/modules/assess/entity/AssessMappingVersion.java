package com.kk.stumanager.modules.assess.entity;

/**
 * PU 类别→综测维度的当前映射版本。
 * 只新增版本、不原地改旧版本：截图分类保留识别时的版本快照。
 */
public final class AssessMappingVersion {

    /** 当前版本（与 lesson65 种子一致） */
    public static final String CURRENT = "V2";

    private AssessMappingVersion() {
    }
}
