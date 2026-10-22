package com.kk.stumanager.common.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 导入模板里的“基础编码参照”行。
 *
 * <p>所有导入模板都会附加这张 Sheet，把当前数据库中的学院/专业/班级编码与名称列出来，
 * 用户不需要再去各管理页查编码。它不是导入数据，只作参照。</p>
 */
@Data
public class ImportReferenceRow {

    @ExcelProperty("层级")
    private String level;

    @ExcelProperty("学院编码")
    private String collegeCode;

    @ExcelProperty("学院名称")
    private String collegeName;

    @ExcelProperty("专业编码")
    private String majorCode;

    @ExcelProperty("专业名称")
    private String majorName;

    @ExcelProperty("班级编码")
    private String classCode;

    @ExcelProperty("班级名称")
    private String className;

    @ExcelProperty("年级")
    private String grade;

    @ExcelProperty("状态")
    private String statusText;
}
