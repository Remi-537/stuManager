package com.kk.stumanager.modules.enlist.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 征兵花名册导入行模型（与「花名册」导出表头逐列一致）。
 *
 * 日期/金额一律按文本接收，由 Service 做宽松解析（兼容 2024-09-01、2024/9/1 等），
 * 避免用户在 Excel 里改了单元格格式就整行导入失败。
 *
 * @ignore
 */
@Data
public class EnlistRosterImport {

    @ExcelProperty(value = "序号", index = 0)
    private String seq;

    @ExcelProperty(value = "批次", index = 1)
    private String batch;

    @ExcelProperty(value = "所在学院", index = 2)
    private String collegeName;

    @ExcelProperty(value = "班级（全称）", index = 3)
    private String className;

    @ExcelProperty(value = "学号", index = 4)
    private String studentNo;

    @ExcelProperty(value = "姓名", index = 5)
    private String name;

    @ExcelProperty(value = "性别", index = 6)
    private String genderText;

    @ExcelProperty(value = "身份证号", index = 7)
    private String idCard;

    @ExcelProperty(value = "籍贯（县级市）", index = 8)
    private String nativePlace;

    @ExcelProperty(value = "本人电话", index = 9)
    private String phone;

    @ExcelProperty(value = "母亲号码", index = 10)
    private String motherPhone;

    @ExcelProperty(value = "父亲电话", index = 11)
    private String fatherPhone;

    @ExcelProperty(value = "家庭详细地址", index = 12)
    private String homeAddress;

    @ExcelProperty(value = "入学时间", index = 13)
    private String enrollDate;

    @ExcelProperty(value = "拟毕业时间", index = 14)
    private String expectedGraduateDate;

    @ExcelProperty(value = "学历层次", index = 15)
    private String educationLevel;

    @ExcelProperty(value = "是否休学", index = 16)
    private String suspended;

    @ExcelProperty(value = "应征地（县级市）", index = 17)
    private String enlistPlace;

    @ExcelProperty(value = "兵种", index = 18)
    private String branchText;

    @ExcelProperty(value = "通知书编号", index = 19)
    private String noticeNo;

    @ExcelProperty(value = "材料收缴", index = 20)
    private String materialStatus;
}
