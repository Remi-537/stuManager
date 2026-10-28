package com.kk.stumanager.modules.enlist.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 学费资助汇总导出模型（21 列，顺序与需求给定表头一致）。
 *
 * 金额写数值单元格（BigDecimal），日期统一 yyyyMMdd 文本（与真实工作文件一致）。
 *
 * @ignore
 */
@Data
public class EnlistTuitionExport {

    @ExcelProperty(value = "序号", index = 0)
    private Integer seq;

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

    @ExcelProperty(value = "应缴学费", index = 15)
    private BigDecimal retireTuitionDue;

    @ExcelProperty(value = "退役复学学费资助金额", index = 16)
    private BigDecimal tuitionAidAmount;

    @ExcelProperty(value = "减免明细", index = 17)
    private String tuitionReduceDetail;

    @ExcelProperty(value = "持卡人姓名", index = 18)
    private String cardHolder;

    @ExcelProperty(value = "银行卡号（建议工商银行卡，一类卡）", index = 19)
    private String bankCardNo;

    @ExcelProperty(value = "开户行（填写到支行）", index = 20)
    private String bankBranch;
}
