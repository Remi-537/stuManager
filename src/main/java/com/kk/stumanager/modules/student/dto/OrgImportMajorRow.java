package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 组织架构导入：专业 Sheet 行。 */
@Data
public class OrgImportMajorRow {

    @ExcelProperty(value = "专业编码", index = 0)
    private String majorCode;

    @ExcelProperty(value = "专业名称", index = 1)
    private String majorName;

    @ExcelProperty(value = "学院编码", index = 2)
    private String collegeCode;

    @ExcelProperty(value = "排序", index = 3)
    private String sort;

    @ExcelProperty(value = "状态", index = 4)
    private String statusText;
}
