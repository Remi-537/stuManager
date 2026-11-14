package com.kk.stumanager.modules.pu.dto;

import lombok.Data;

/** PU 类别 → 综测维度映射行（assess_pu_category_mapping 只读）。 */
@Data
public class PuCategoryMappingRow {

    private Integer puCategory;

    /** 维度码；类别 9 为 null */
    private String dimensionCode;
}