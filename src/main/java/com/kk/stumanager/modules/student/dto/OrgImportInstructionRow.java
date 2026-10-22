package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 组织架构导入模板的填写说明行。 */
@Data
public class OrgImportInstructionRow {

    @ExcelProperty(value = "项目", index = 0)
    private String item;

    @ExcelProperty(value = "说明", index = 1)
    private String content;
}
