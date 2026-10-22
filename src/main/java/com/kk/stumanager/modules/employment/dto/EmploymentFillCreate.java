package com.kk.stumanager.modules.employment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 就业升学填报入参（学生本人）
 *
 * 一人一年一条；驳回后可重新填报（新记录）。
 */
@Data
public class EmploymentFillCreate {

    /** 毕业年份（必填，格式 yyyy） */
    /** 业务字段：graduateYear */
    @NotBlank(message = "毕业年份不能为空")
    @Pattern(regexp = "^\\d{4}$", message = "毕业年份格式应为 yyyy")
    private String graduateYear;

    /** 去向类型（必填）：1就业 2升学 3考公 4创业 5待就业 6其他 */
    /** 业务字段：destinationType */
    @NotNull(message = "去向类型不能为空")
    @Min(value = 1, message = "去向类型取值 1~6")
    @Max(value = 6, message = "去向类型取值 1~6")   // 第 41 课：脏码会被 TINYINT 照单全收
    private Integer destinationType;

    /** 单位名称（可空，最长 200 个字符） */
    /** 业务字段：companyName */
    @Size(max = 200, message = "单位名称最长 200 个字符")
    private String companyName;

    /** 职位（可空，最长 100 个字符） */
    /** 业务字段：position */
    @Size(max = 100, message = "职位最长 100 个字符")
    private String position;

    /** 录取院校（可空，最长 200 个字符） */
    /** 业务字段：schoolName */
    @Size(max = 200, message = "录取院校最长 200 个字符")
    private String schoolName;

    /** 录取专业（可空，最长 100 个字符） */
    /** 业务字段：major */
    @Size(max = 100, message = "录取专业最长 100 个字符")
    private String major;

    /** 薪资（可空，≥0） */
    /** 业务字段：salary */
    @DecimalMin(value = "0", message = "薪资不能为负")   // 第 41 课：注释承诺 ≥0，前端 el-input-number 拦不住接口调用
    private BigDecimal salary;

    /** 备注（可空，最长 500 个字符） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
