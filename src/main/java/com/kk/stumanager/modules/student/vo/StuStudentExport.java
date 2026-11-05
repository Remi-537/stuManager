package com.kk.stumanager.modules.student.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 学生花名册导出模型：严格按 37 列新生录取表格顺序输出。
 *
 * 编码入库、文案出库：性别、出生日期在 Service 中转换后再写入。
 *
 * 非 API 模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class StuStudentExport {

    @ExcelProperty("录取通知书编号")
    private String admissionNoticeNo;

    @ExcelProperty("考生号")
    private String candidateNo;

    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("班级")
    private String className;

    @ExcelProperty("学号")
    private String userNo;

    @ExcelProperty("性别")
    private String genderText;

    @ExcelProperty("外语语种")
    private String foreignLanguage;

    @ExcelProperty("生源省份")
    private String sourceProvince;

    @ExcelProperty("考生特长")
    private String specialty;

    @ExcelProperty("志愿号")
    private Integer volunteerNo;

    @ExcelProperty("投档成绩")
    private BigDecimal admissionScore;

    @ExcelProperty("所属院系")
    private String collegeName;

    @ExcelProperty("录取专业")
    private String majorName;

    @ExcelProperty("出生日期")
    private String birthDateText;

    @ExcelProperty("政治面貌")
    private String politicalStatus;

    @ExcelProperty("民族")
    private String nationality;

    @ExcelProperty("考生类型")
    private String candidateType;

    @ExcelProperty("报考科类")
    private String examCategory;

    @ExcelProperty("考生类别")
    private String candidateCategory;

    @ExcelProperty("毕业类别")
    private String graduationCategory;

    @ExcelProperty("毕业中学代码")
    private String highSchoolCode;

    @ExcelProperty("毕业中学")
    private String highSchool;

    @ExcelProperty("民族1")
    private String nationality1;

    @ExcelProperty("考生户籍")
    private String householdAddress;

    @ExcelProperty("证件类别")
    private String idType;

    @ExcelProperty("通讯地址")
    private String contactAddress;

    @ExcelProperty("邮政编码")
    private String postalCode;

    @ExcelProperty("联系手机1")
    private String phone;

    @ExcelProperty("联系手机2")
    private String phone2;

    @ExcelProperty("收件人")
    private String recipient;

    @ExcelProperty("考生奖励和处分")
    private String rewardsPunishments;

    @ExcelProperty("总分")
    private BigDecimal totalScore;

    @ExcelProperty("信息技术")
    private BigDecimal informationTechnologyScore;

    @ExcelProperty("照顾分")
    private BigDecimal bonusScore;

    @ExcelProperty("文化总分")
    private BigDecimal cultureTotalScore;

    @ExcelProperty("文化投档分")
    private BigDecimal cultureAdmissionScore;

    @ExcelProperty("专业基准分")
    private BigDecimal majorBaseScore;
}
