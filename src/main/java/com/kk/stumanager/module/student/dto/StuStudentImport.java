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

    /** 身份证号（可空，最长 18 位）。第 7 列 */
    @ExcelProperty(value = "身份证号", index = 6)
    private String idCard;

    /** 生源地（可空，如 山东济南）。第 8 列 */
    @ExcelProperty(value = "生源地", index = 7)
    private String nativePlace;

    /** 宿舍楼（可空）。第 9 列 */
    @ExcelProperty(value = "宿舍楼", index = 8)
    private String dormBuilding;

    /** 宿舍号（可空）。第 10 列 */
    @ExcelProperty(value = "宿舍号", index = 9)
    private String dormRoom;

    /** 学籍状态：在读/休学/退学/毕业/入伍保留学籍（可空，默认在读）。第 11 列 */
    @ExcelProperty(value = "学籍状态", index = 10)
    private String statusText;
}
