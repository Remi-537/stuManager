package com.kk.stumanager.modules.enlist.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 退役学生助学金汇总导出行：列结构与「退役复学汇总表」助学金 Sheet 逐列一致，
 * 导出文件可回灌导入。日期与真实文件同格式（yyyyMMdd）。
 */
@Data
public class EnlistGrantExport {

    @ExcelProperty(value = "序号", index = 0)
    private Integer seq;

    @ExcelProperty(value = "学院", index = 1)
    private String collegeName;

    @ExcelProperty(value = "专业（全称）", index = 2)
    private String majorName;

    @ExcelProperty(value = "班级（全称）", index = 3)
    private String className;

    @ExcelProperty(value = "学生姓名", index = 4)
    private String name;

    @ExcelProperty(value = "身份证号码（最后一位为字母X必须大写）", index = 5)
    private String idCard;

    @ExcelProperty(value = "入伍前入学时间", index = 6)
    private String enrollDate;

    @ExcelProperty(value = "入伍时间", index = 7)
    private String enlistTime;

    @ExcelProperty(value = "退伍时间", index = 8)
    private String retireTime;

    @ExcelProperty(value = "复学时间", index = 9)
    private String resumeTime;

    @ExcelProperty(value = "在校就读时间（填写1个月、2个月、3个月等）", index = 10)
    private String studyDuration;

    @ExcelProperty(value = "退役身份（填写士兵、士官、军官中的一种）", index = 11)
    private String retireIdentity;

    @ExcelProperty(value = "参加何种考试考入本校（填写高考、对口升学、单招中的一种）", index = 12)
    private String entranceExam;

    @ExcelProperty(value = "退役证书编号", index = 13)
    private String retireCertNo;

    @ExcelProperty(value = "手机号码", index = 14)
    private String contactPhone;

    @ExcelProperty(value = "学年", index = 15)
    private String grantYear;

    @ExcelProperty(value = "学期", index = 16)
    private String grantTerm;

    @ExcelProperty(value = "退役士兵助学金档次", index = 17)
    private String grantLevel;

    @ExcelProperty(value = "助学金金额/（1850元/每学期）", index = 18)
    private java.math.BigDecimal grantAmount;

    @ExcelProperty(value = "银行卡号（建议工商银行卡）", index = 19)
    private String bankCardNo;

    @ExcelProperty(value = "开户行（填写到支行）", index = 20)
    private String bankBranch;
}
