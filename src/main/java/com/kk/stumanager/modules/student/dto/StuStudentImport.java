package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 新生录取表格导入行模型（39 列：38 个标准列 + 家庭地址兼容列）。
 *
 * 模板下载使用 {@link StuStudentImportTemplate}（严格 38 列）；
 * 读取时额外兼容“家庭地址”表头，旧文件把通讯地址写成家庭地址也能导入。
 *
 * 非 API 模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class StuStudentImport {

    @ExcelProperty("录取通知书编号")
    private String admissionNoticeNo;

    @ExcelProperty("考生号")
    private String candidateNo;

    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("班级")
    private String className;

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("性别")
    private String gender;

    @ExcelProperty("外语语种")
    private String foreignLanguage;

    @ExcelProperty("生源省份")
    private String sourceProvince;

    @ExcelProperty("考生特长")
    private String specialty;

    @ExcelProperty("志愿号")
    private String volunteerNo;

    @ExcelProperty("投档成绩")
    private String admissionScore;

    @ExcelProperty("所属院系")
    private String collegeName;

    @ExcelProperty("录取专业")
    private String majorName;

    @ExcelProperty("出生日期")
    private String birthDate;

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
    private String householdRegistration;

    @ExcelProperty("证件类别")
    private String idType;

    @ExcelProperty("证件号码")
    private String idNumber;

    @ExcelProperty("通讯地址")
    private String contactAddress;

    /** 兼容列：部分高校表格把通讯地址写成“家庭地址” */
    @ExcelProperty("家庭地址")
    private String familyAddress;

    @ExcelProperty("邮政编码")
    private String postalCode;

    @ExcelProperty("联系手机1")
    private String phone1;

    @ExcelProperty("联系手机2")
    private String phone2;

    @ExcelProperty("收件人")
    private String recipient;

    @ExcelProperty("考生奖励和处分")
    private String rewardsPunishments;

    @ExcelProperty("总分")
    private String totalScore;

    @ExcelProperty("信息技术")
    private String informationTechnologyScore;

    @ExcelProperty("照顾分")
    private String bonusScore;

    @ExcelProperty("文化总分")
    private String cultureTotalScore;

    @ExcelProperty("文化投档分")
    private String cultureAdmissionScore;

    @ExcelProperty("专业基准分")
    private String majorBaseScore;
}
