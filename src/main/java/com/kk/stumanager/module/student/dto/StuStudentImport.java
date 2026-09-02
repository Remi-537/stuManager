package com.kk.stumanager.module.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 学生导入的「行模型」：Excel 的一行 ↔ 本类的一个对象。
 *
 * EasyExcel 读文件时，按 @ExcelProperty 的 index 把每一列的值塞进对应字段，
 * 然后把这个对象交给监听器（StuStudentImportListener）——你不需要写任何"解析单元格"的代码。
 *
 * 字段类型跟着 Excel 列的内容走：数字列（性别 0/1/2）→ Integer；文本列 → String。
 * 列错位（第 3 列填了"男"而不是数字）时 EasyExcel 会当数据转换异常处理，不算致命错误。
 *
 * 你的任务：按 TODO-1~6 补全 6 个字段（完整答案：教程文档第 10 课第 3 步）。
 * index 从 0 开始数：第 1 列 = index 0，第 2 列 = index 1，以此类推。
 */
@Data
public class StuStudentImport {

    // TODO-1: 学号（必填，Excel 第 1 列）     → private String studentNo;   + @ExcelProperty(index = 0)
    // TODO-2: 姓名（必填，第 2 列）           → private String name;        + @ExcelProperty(index = 1)
    // TODO-3: 性别 0未知/1男/2女（第 3 列）   → private Integer gender;     + @ExcelProperty(index = 2)
    // TODO-4: 班级编码（必填，第 4 列，如 SE2401；编码人看得懂，Service 负责解析成 id）
    //         → private String classCode;      + @ExcelProperty(index = 3)
    // TODO-5: 入学年份（第 5 列，如 2024）    → private String enrollYear;  + @ExcelProperty(index = 4)
    // TODO-6: 联系电话（第 6 列）             → private String phone;       + @ExcelProperty(index = 5)
}
