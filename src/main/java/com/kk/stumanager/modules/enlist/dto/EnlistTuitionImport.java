package com.kk.stumanager.modules.enlist.dto;

import com.alibaba.excel.annotation.ExcelIgnore;
import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 学费资助汇总导入行模型（与「汇总表」导出表头逐列一致）。
 *
 * 按身份证号匹配学生；日期/金额按文本接收，由 Service 宽松解析。
 *
 * @ignore
 */
@Data
public class EnlistTuitionImport {

    @ExcelProperty(value = "序号", index = 0)
    private String seq;

    @ExcelProperty(value = "姓名", index = 1)
    private String name;

    @ExcelProperty(value = "性别", index = 2)
    private String genderText;

    @ExcelProperty(value = "身份证号码（最后一位为字母X必须大写）", index = 3)
    private String idCard;

    @ExcelProperty(value = "学制（填写2、3、4等）", index = 4)
    private String schoolingYears;

    @ExcelProperty(value = "学院", index = 5)
    private String collegeName;

    @ExcelProperty(value = "专业（全称）", index = 6)
    private String majorName;

    @ExcelProperty(value = "班级（全称）", index = 7)
    private String className;

    @ExcelProperty(value = "入学时间", index = 8)
    private String enrollDate;

    @ExcelProperty(value = "入伍时间", index = 9)
    private String enlistTime;

    @ExcelProperty(value = "退役时间", index = 10)
    private String retireTime;

    @ExcelProperty(value = "复学时间", index = 11)
    private String resumeTime;

    @ExcelProperty(value = "毕业时间", index = 12)
    private String graduateTime;

    @ExcelProperty(value = "复学就读年限", index = 13)
    private String resumeYears;

    @ExcelProperty(value = "复学就读学历层次（填写专科（高职）、专升本、本科中的一种）", index = 14)
    private String resumeEducationLevel;

    @ExcelProperty(value = "退役复学应缴学费", index = 15)
    private String retireTuitionDue;

    @ExcelProperty(value = "学费资助金额", index = 16)
    private String tuitionAidAmount;

    @ExcelProperty(value = "减免明细", index = 17)
    private String tuitionReduceDetail;

    @ExcelProperty(value = "持卡人姓名", index = 18)
    private String cardHolder;

    @ExcelProperty(value = "银行卡号（建议工商银行卡，一类卡）", index = 19)
    private String bankCardNo;

    @ExcelProperty(value = "开户行（填写到支行）", index = 20)
    private String bankBranch;

    // ===== 第 81 课：真实汇总表的补偿/助学金布局字段（导入改按表头名匹配，注解仅防模板写出） =====

    /** 手机号码（助学金布局） */
    @ExcelIgnore
    private String contactPhone;

    /** 学费补偿金额（补偿布局） */
    @ExcelIgnore
    private String compensationAmount;

    /** 补偿明细（补偿布局） */
    @ExcelIgnore
    private String compensationDetail;

    /** 与学生关系（补偿布局） */
    @ExcelIgnore
    private String relationship;

    /** 持卡人手机号（补偿布局） */
    @ExcelIgnore
    private String cardHolderPhone;

    /** 联系人手机号（补偿布局） */
    @ExcelIgnore
    private String contactPersonPhone;

    /** 在校就读时间（助学金布局） */
    @ExcelIgnore
    private String studyDuration;

    /** 退役身份：士兵/士官/军官（助学金布局） */
    @ExcelIgnore
    private String retireIdentity;

    /** 参加何种考试考入本校（助学金布局） */
    @ExcelIgnore
    private String entranceExam;

    /** 退役证书编号（助学金布局） */
    @ExcelIgnore
    private String retireCertNo;

    /** 助学金档次（助学金布局） */
    @ExcelIgnore
    private String grantLevel;

    /** 助学金学年（助学金布局） */
    @ExcelIgnore
    private String grantYear;

    /** 助学金学期（助学金布局） */
    @ExcelIgnore
    private String grantTerm;

    /** 助学金金额（助学金布局） */
    @ExcelIgnore
    private String grantAmount;

    /** 备注（补偿布局） */
    @ExcelIgnore
    private String remark;
}
