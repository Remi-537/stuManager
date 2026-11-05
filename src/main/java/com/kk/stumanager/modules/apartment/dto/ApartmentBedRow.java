package com.kk.stumanager.modules.apartment.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 床位安排导入与导出共用的 Excel 行模型；列名及索引是外部文件契约，修改需同步验证模板、导入与导出。
 *
 * @ignore
 */
@Data
public class ApartmentBedRow {
    @ExcelProperty(value = "学工号", index = 0)
    private String studentNo;
    @ExcelProperty(value = "姓名", index = 1)
    private String studentName;
    @ExcelProperty(value = "预计入住日期(格式：2021-09-01)", index = 2)
    private String expectedCheckIn;
    @ExcelProperty(value = "预计离宿时间(格式：2022-7-01)", index = 3)
    private String expectedCheckOut;
    @ExcelProperty(value = "收费标准（元）", index = 4)
    private String feeStandard;
    @ExcelProperty(value = "住宿地址", index = 5)
    private String address;
    @ExcelProperty(value = "校区", index = 6)
    private String campus;
    @ExcelProperty(value = "园区", index = 7)
    private String park;
    @ExcelProperty(value = "楼栋", index = 8)
    private String building;
    @ExcelProperty(value = "单元", index = 9)
    private String unit;
    @ExcelProperty(value = "楼层", index = 10)
    private String floor;
    @ExcelProperty(value = "套间", index = 11)
    private String suite;
    @ExcelProperty(value = "房间", index = 12)
    private String room;
    @ExcelProperty(value = "床位", index = 13)
    private String bed;
}
