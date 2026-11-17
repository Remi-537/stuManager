package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ContentStyle;
import lombok.Data;

/** 学生处学籍表下载模板，严格按学校 28 列顺序；学号ID是外部标识，不是系统主键。 */
@Data
@ContentStyle(dataFormat = 49)
public class StuStudentImportTemplate {
    @ExcelProperty(value = "学号ID", index = 0)
    private String schoolStudentId;

    @ExcelProperty(value = "学号", index = 1)
    private String studentNo;

    @ExcelProperty(value = "姓名", index = 2)
    private String name;

    @ExcelProperty(value = "性别", index = 3)
    private String gender;

    @ExcelProperty(value = "学院名称", index = 4)
    private String collegeName;

    @ExcelProperty(value = "专业名称", index = 5)
    private String majorName;

    @ExcelProperty(value = "班级名称", index = 6)
    private String className;

    @ExcelProperty(value = "学历层次", index = 7)
    private String educationLevel;

    @ExcelProperty(value = "考生号", index = 8)
    private String candidateNo;

    @ExcelProperty(value = "年级", index = 9)
    private String enrollYear;

    @ExcelProperty(value = "学制", index = 10)
    private String studyLength;

    @ExcelProperty(value = "民族", index = 11)
    private String nationality;

    @ExcelProperty(value = "政治面貌", index = 12)
    private String politicalStatus;

    @ExcelProperty(value = "出生日期", index = 13)
    private String birthDate;

    @ExcelProperty(value = "入学日期", index = 14)
    private String enrollmentDate;

    @ExcelProperty(value = "生源地", index = 15)
    private String sourceProvince;

    @ExcelProperty(value = "证件类型", index = 16)
    private String idType;

    @ExcelProperty(value = "证件号码", index = 17)
    private String idNumber;

    @ExcelProperty(value = "籍贯", index = 18)
    private String nativePlace;

    @ExcelProperty(value = "手机号码", index = 19)
    private String phone1;

    @ExcelProperty(value = "邮政编码", index = 20)
    private String postalCode;

    @ExcelProperty(value = "家庭地址", index = 21)
    private String familyAddress;

    @ExcelProperty(value = "家庭电话", index = 22)
    private String homePhone;

    @ExcelProperty(value = "入学总分", index = 23)
    private String totalScore;

    @ExcelProperty(value = "考生类别", index = 24)
    private String candidateCategory;

    @ExcelProperty(value = "考生来源", index = 25)
    private String candidateSource;

    @ExcelProperty(value = "考试类型", index = 26)
    private String examType;

    @ExcelProperty(value = "毕业中学", index = 27)
    private String highSchool;
}
