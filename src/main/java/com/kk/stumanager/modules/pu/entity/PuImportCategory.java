package com.kk.stumanager.modules.pu.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PU 截图分类明细（pu_import_category）：每次识别固定写 1~9 九行。
 *
 * dimension_code 是识别时按映射版本算出的快照；类别 9（其它）为 null——
 * 它计入 PU 总分，但不进入综测五维。
 */
@Data
public class PuImportCategory {

    private Long id;

    private Long importId;

    /** PU 类别 1~9 */
    private Integer puCategory;

    private String categoryName;

    private BigDecimal puScore;

    /** 映射到的综测维度；9 类为 null */
    private String dimensionCode;

    private String mappingVersion;

    private LocalDateTime createTime;
}