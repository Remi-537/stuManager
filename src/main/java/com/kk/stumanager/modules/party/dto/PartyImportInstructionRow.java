package com.kk.stumanager.modules.party.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 党员档案导入模板的填写说明行。 */
@Data
public class PartyImportInstructionRow {

    @ExcelProperty(value = "项目", index = 0)
    private String item;

    @ExcelProperty(value = "说明", index = 1)
    private String content;
}
