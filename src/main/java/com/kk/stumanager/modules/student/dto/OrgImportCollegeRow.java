package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 组织架构导入：学院 Sheet 行。 */
@Data
public class OrgImportCollegeRow {

    @ExcelProperty(value = "学院编码", index = 0)
    private String collegeCode;

    @ExcelProperty(value = "学院名称", index = 1)
    private String collegeName;

    @ExcelProperty(value = "排序", index = 2)
    private String sort;

    @ExcelProperty(value = "状态", index = 3)
    private String statusText;
}
