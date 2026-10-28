package com.kk.stumanager.modules.enlist.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 信息采集表导出行：列结构与「征兵工作资料」信息采集表逐列一致（含双层表头），
 * 导出文件可回灌导入。家长数据取 enlist_record 的 father/mother/preferential 字段。
 */
@Data
public class EnlistFamilyExport {

    @ExcelProperty(value = "序号", index = 0)
    private Integer seq;

    @ExcelProperty(value = "单位", index = 1)
    private String unit;

    @ExcelProperty(value = "姓名", index = 2)
    private String name;

    @ExcelProperty(value = "公民身份证号", index = 3)
    private String idCard;

    @ExcelProperty(value = {"父亲信息", "姓名"}, index = 4)
    private String fatherName;

    @ExcelProperty(value = {"父亲信息", "身份证"}, index = 5)
    private String fatherIdCard;

    @ExcelProperty(value = {"父亲信息", "联系电话"}, index = 6)
    private String fatherPhone;

    @ExcelProperty(value = {"母亲信息", "姓名"}, index = 7)
    private String motherName;

    @ExcelProperty(value = {"母亲信息", "身份证"}, index = 8)
    private String motherIdCard;

    @ExcelProperty(value = {"母亲信息", "联系电话"}, index = 9)
    private String motherPhone;

    @ExcelProperty(value = {"家庭优待金发至父母", "称谓"}, index = 10)
    private String preferentialTitle;

    @ExcelProperty(value = {"家庭优待金发至父母", "姓名"}, index = 11)
    private String preferentialName;
}
