package com.kk.stumanager.module.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 学生导入的「行模型」：Excel 的一行 ↔ 本类的一个对象。
 *
 * EasyExcel 读文件时，按 @ExcelProperty 的 index 把每一列的值塞进对应字段，
 * 然后把这个对象交给监听器（StuStudentImportListener）——你不需要写任何"解析单元格"的代码。
 *
 * @ExcelProperty(value = "学号", index = 0) 两个属性的分工：
 *   value = 写方向（生成模板/导出）时的表头名；index = 读方向绑定第几列（从 0 开始数）。
 *
 * 性别列是 String 而不是 Integer（第 10.5 课增强）：兼容 "男/女" 中文和 "0/1/2" 数字，
 * 翻译成编码的动作放在监听器里——行模型只负责搬运，不负责理解。
 */
@Data
public class StuStudentImport {

    /** 学号（必填）。Excel 第 1 列 */
    @ExcelProperty(value = "学号", index = 0)
    private String studentNo;

    /** 姓名（必填）。第 2 列 */
    @ExcelProperty(value = "姓名", index = 1)
    private String name;

    /** 性别：支持 男/女/0/1/2（监听器翻译成 1男/2女/0未知）。第 3 列 */
    @ExcelProperty(value = "性别", index = 2)
    private String gender;

    /** 班级编码（必填，如 SE2401）。第 4 列。
     *  为什么填编码而不是班级 id？① 人看得懂、Excel 好维护；② 出错信息能直接引用原值。
     *  Service 层负责把编码解析成 id（见 StuStudentServiceImpl.create 的班级解析）。 */
    @ExcelProperty(value = "班级编码", index = 3)
    private String classCode;

    /** 入学年份，如 2024。第 5 列 */
    @ExcelProperty(value = "入学年份", index = 4)
    private String enrollYear;

    /** 联系电话。第 6 列 */
    @ExcelProperty(value = "联系电话", index = 5)
    private String phone;
}
