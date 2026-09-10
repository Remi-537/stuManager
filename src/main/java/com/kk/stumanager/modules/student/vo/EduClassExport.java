package com.kk.stumanager.modules.student.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 班级导出模型：按 @ExcelProperty 顺序生成列（写方向）。
 *
 * 与学生的差异：① 班级导出不做数据权限过滤；
 *              ② 状态翻译只有 0正常/1停用。
 *
 * 非 API 模型：EasyExcel 的行模型（Excel 读写用），不是接口的请求/响应模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class EduClassExport {

    @ExcelProperty("班级编码")
    private String classCode;

    @ExcelProperty("班级名称")
    private String className;

    @ExcelProperty("年级")
    private String grade;

    @ExcelProperty("学院")
    private String collegeName;

    @ExcelProperty("专业")
    private String majorName;

    @ExcelProperty("辅导员")
    private String counselorName;

    @ExcelProperty("状态")
    private String statusText;

    @ExcelProperty("排序")
    private Integer sort;
}
