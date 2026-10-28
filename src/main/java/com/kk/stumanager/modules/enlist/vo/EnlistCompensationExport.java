package com.kk.stumanager.modules.enlist.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 学费补偿汇总导出行：列结构与「退役复学汇总表」学费补偿 Sheet 逐列一致，
 * 导出文件可回灌导入。日期与真实文件同格式（yyyyMMdd）。
 */
@Data
public class EnlistCompensationExport {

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

    @ExcelProperty(value = "毕业时间", index = 9)
    private String graduateTime;

    @ExcelProperty(value = "入伍时间", index = 10)
    private String enlistTime;

    @ExcelProperty(value = "应缴学费", index = 11)
    private java.math.BigDecimal retireTuitionDue;

    @ExcelProperty(value = "学费补偿金额", index = 12)
    private java.math.BigDecimal compensationAmount;

    @ExcelProperty(value = "补偿明细", index = 13)
    private String compensationDetail;

    @ExcelProperty(value = "与学生关系", index = 14)
    private String relationship;

    @ExcelProperty(value = "持卡人姓名", index = 15)
    private String cardHolder;

    @ExcelProperty(value = "银行卡号（建议工商银行卡，一类卡）", index = 16)
    private String bankCardNo;

    @ExcelProperty(value = "开户行（填写到支行）", index = 17)
    private String bankBranch;

    @ExcelProperty(value = "持卡人手机号", index = 18)
    private String cardHolderPhone;

    @ExcelProperty(value = "联系人手机号", index = 19)
    private String contactPersonPhone;

    @ExcelProperty(value = "备注", index = 20)
    private String remark;
}
