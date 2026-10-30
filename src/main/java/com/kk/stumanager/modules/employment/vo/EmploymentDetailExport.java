package com.kk.stumanager.modules.employment.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 就业协议班级明细导出模型（第 83 课）。
 *
 * 比真实文件多「去向类型」「单位性质」两列，保证导出文件可直接回灌导入。
 *
 * @ignore
 */
@Data
public class EmploymentDetailExport {

    @ExcelProperty(value = "序号", index = 0)
    private Integer seq;

    @ExcelProperty(value = "班级", index = 1)
    private String className;

    @ExcelProperty(value = "学号", index = 2)
    private String studentNo;

    @ExcelProperty(value = "姓名", index = 3)
    private String studentName;

    @ExcelProperty(value = "工作单位", index = 4)
    private String companyName;

    @ExcelProperty(value = "单位性质", index = 5)
    private String employerNatureText;

    @ExcelProperty(value = "去向类型", index = 6)
    private String agreementTypeText;

    @ExcelProperty(value = "申请日期", index = 7)
    private String applyDate;

    @ExcelProperty(value = "盖章上传日期", index = 8)
    private String stampDate;

    @ExcelProperty(value = "备注", index = 9)
    private String remark;

    @ExcelProperty(value = "校内指导老师", index = 10)
    private String teacherName;
}
