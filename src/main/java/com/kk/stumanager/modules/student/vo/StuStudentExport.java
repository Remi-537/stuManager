package com.kk.stumanager.modules.student.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 花名册导出模型：EasyExcel 写文件时按 @ExcelProperty 的顺序生成列（写方向，与导入相反）。
 *
 * 与导入行模型的区别：导出是给「人」看的，性别/学籍状态要翻译成中文文案，
 * 而不是数据库里的 0/1 编码——「编码入库、文案出库」原则。
 *
 * 非 API 模型：EasyExcel 的行模型（Excel 读写用），不是接口的请求/响应模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class StuStudentExport {

    @ExcelProperty("学号")
    private String userNo;

    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("性别")
    private String genderText;   // 男/女/未知（不是 0/1，翻译逻辑在 Service 的 toExportRow 里）

    @ExcelProperty("班级")
    private String className;

    @ExcelProperty("学院")
    private String collegeName;

    @ExcelProperty("专业")
    private String majorName;

    @ExcelProperty("入学年份")
    private String enrollYear;

    @ExcelProperty("学籍状态")
    private String statusText;   // 在读/休学/退学/毕业/入伍保留学籍

    @ExcelProperty("联系电话")
    private String phone;   // 明文（第 31 课：接口出参一律脱敏，但导出是授权下载、花名册要能直接联系学生）
}
