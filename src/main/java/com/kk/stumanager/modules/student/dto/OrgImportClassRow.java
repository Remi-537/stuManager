package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 组织架构导入：班级 Sheet 行。 */
@Data
public class OrgImportClassRow {

    @ExcelProperty(value = "班级编码", index = 0)
    private String classCode;

    @ExcelProperty(value = "班级名称", index = 1)
    private String className;

    @ExcelProperty(value = "年级", index = 2)
    private String grade;

    @ExcelProperty(value = "学院编码", index = 3)
    private String collegeCode;

    @ExcelProperty(value = "专业编码", index = 4)
    private String majorCode;

    @ExcelProperty(value = "辅导员工号", index = 5)
    private String counselorNo;

    @ExcelProperty(value = "排序", index = 6)
    private String sort;

    @ExcelProperty(value = "状态", index = 7)
    private String statusText;
}
