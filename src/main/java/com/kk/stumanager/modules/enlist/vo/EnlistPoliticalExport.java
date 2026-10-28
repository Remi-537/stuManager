package com.kk.stumanager.modules.enlist.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 政审统计导出行：列结构与「征兵工作资料」政审统计 Sheet 逐列一致，导出文件可回灌导入。
 */
@Data
public class EnlistPoliticalExport {

    @ExcelProperty(value = "序号", index = 0)
    private Integer seq;

    @ExcelProperty(value = "批次", index = 1)
    private String batch;

    @ExcelProperty(value = "学院", index = 2)
    private String collegeName;

    @ExcelProperty(value = "班级（专业全称）", index = 3)
    private String className;

    @ExcelProperty(value = "班主任", index = 4)
    private String classTeacher;

    @ExcelProperty(value = "政审学生", index = 5)
    private String reviewStudents;

    @ExcelProperty(value = "学历情况", index = 6)
    private String educationStatus;

    @ExcelProperty(value = "学制", index = 7)
    private String schoolingYears;

    @ExcelProperty(value = "邮政运单号", index = 8)
    private String trackingNo;

    @ExcelProperty(value = "收件人", index = 9)
    private String receiver;

    @ExcelProperty(value = "收件地址", index = 10)
    private String receiverAddress;

    @ExcelProperty(value = "寄件人", index = 11)
    private String sender;

    @ExcelProperty(value = "备注", index = 12)
    private String remark;
}
