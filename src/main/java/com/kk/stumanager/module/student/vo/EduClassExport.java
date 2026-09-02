package com.kk.stumanager.module.student.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 班级导出模型（照抄 StuStudentExport，第 10 课作业 4）。
 *
 * 与学生的差异：① 班级没有"数据权限"，导出不做 applyScope；
 *              ② 状态翻译只有 0正常/1停用；辅导员姓名由 XML JOIN 带出（EduClassVO.counselorName）。
 *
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
