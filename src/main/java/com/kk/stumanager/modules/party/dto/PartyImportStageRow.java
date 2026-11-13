package com.kk.stumanager.modules.party.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 党员档案导入模板的阶段参照行。 */
@Data
public class PartyImportStageRow {

    @ExcelProperty(value = "阶段码", index = 0)
    private Integer stageCode;

    @ExcelProperty(value = "阶段名称", index = 1)
    private String stageText;

    @ExcelProperty(value = "对应身份", index = 2)
    private String identityText;
}
