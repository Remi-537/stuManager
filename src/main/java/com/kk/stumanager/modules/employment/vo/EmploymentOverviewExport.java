package com.kk.stumanager.modules.employment.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 就业情况总览导出模型（第 83 课）：表头与真实工作文件一致。
 *
 * @ignore
 */
@Data
public class EmploymentOverviewExport {

    @ExcelProperty(value = "班级", index = 0)
    private String className;

    @ExcelProperty(value = "班主任", index = 1)
    private String counselorName;

    @ExcelProperty(value = "班级人数", index = 2)
    private Long studentCount;

    @ExcelProperty(value = "申请纸质就业协议数", index = 3)
    private Long appliedCount;

    @ExcelProperty(value = "网签完成数", index = 4)
    private Long completedCount;

    @ExcelProperty(value = "个体工商户数量", index = 5)
    private Long individualCount;

    @ExcelProperty(value = "网签完成百分比", index = 6)
    private String completeRate;
}
