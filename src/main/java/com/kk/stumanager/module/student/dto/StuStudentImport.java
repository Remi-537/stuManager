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
 */
@Data
public class StuStudentImport {

    /** 学号（必填）。@ExcelProperty(index = 0)：绑定 Excel 第 1 列——index 从 0 开始数 */
    @ExcelProperty(index = 0)
    private String studentNo;

    /** 姓名（必填）。第 2 列 */
    @ExcelProperty(index = 1)
    private String name;

    /** 性别：0未知 1男 2女。第 3 列（数字） */
    @ExcelProperty(index = 2)
    private Integer gender;

    /** 班级编码（必填，如 SE2401）。第 4 列。
     *  为什么填编码而不是班级 id？① 人看得懂、Excel 好维护；② 出错信息能直接引用原值。
     *  Service 层负责把编码解析成 id（见 StuStudentServiceImpl.create 的班级解析）。 */
    @ExcelProperty(index = 3)
    private String classCode;

    /** 入学年份，如 2024。第 5 列 */
    @ExcelProperty(index = 4)
    private String enrollYear;

    /** 联系电话。第 6 列 */
    @ExcelProperty(index = 5)
    private String phone;
}
