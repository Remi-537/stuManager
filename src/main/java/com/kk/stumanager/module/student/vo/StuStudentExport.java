package com.kk.stumanager.module.student.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 花名册导出模型：EasyExcel 写文件时按 @ExcelProperty 的顺序生成列（写方向，与导入相反）。
 *
 * 与导入行模型的区别：导出是给「人」看的，性别/学籍状态要翻译成中文文案，
 * 而不是数据库里的 0/1 编码——「编码入库、文案出库」原则。
 *
 * 你的任务：按 TODO-1~9 补全 9 个字段（完整答案：教程文档第 10 课第 6 步）。
 * 写方向的 @ExcelProperty 传的是【表头名】（"学号"），不是 index。
 */
@Data
public class StuStudentExport {

    // TODO-1: 学号   → private String userNo;      + @ExcelProperty("学号")
    // TODO-2: 姓名   → private String name;        + @ExcelProperty("姓名")
    // TODO-3: 性别   → private String genderText;  + @ExcelProperty("性别")   ← 男/女/未知，不是 0/1
    // TODO-4: 班级   → private String className;   + @ExcelProperty("班级")
    // TODO-5: 学院   → private String collegeName; + @ExcelProperty("学院")
    // TODO-6: 专业   → private String majorName;   + @ExcelProperty("专业")
    // TODO-7: 入学年份 → private String enrollYear; + @ExcelProperty("入学年份")
    // TODO-8: 学籍状态 → private String statusText; + @ExcelProperty("学籍状态") ← 在读/休学/退学/毕业/入伍保留学籍
    // TODO-9: 联系电话 → private String phone;      + @ExcelProperty("联系电话")
}
