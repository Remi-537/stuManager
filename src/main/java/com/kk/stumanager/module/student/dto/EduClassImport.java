package com.kk.stumanager.module.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 班级导入的「行模型」：Excel 一行 ↔ 一个对象（照抄 StuStudentImport 的套路，第 10 课作业 4）。
 *
 * 与学生的差异：班级同时挂学院+专业，Excel 里填【编码】（学院编码如 CS、专业编码如 SE），
 * Service 负责把编码解析成 id（EduClassServiceImpl.create 的「编码解析」段——骨架已代建）。
 *
 */
@Data
public class EduClassImport {

    @ExcelProperty(value = "班级编码", index = 0)
    private String classCode;

    @ExcelProperty(value = "班级名称", index = 1)
    private String className;

    @ExcelProperty(value = "年级", index = 2)
    private String grade;

    @ExcelProperty(value = "学院编码", index = 3)
    private String collegeCode;

    @ExcelProperty(value = "专业编码", index = 4)
    private String majorCode;

}
