package com.kk.stumanager.modules.party.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 党员档案导入模板的支部参照行。 */
@Data
public class PartyImportBranchRow {

    @ExcelProperty(value = "支部名称", index = 0)
    private String branchName;
}
