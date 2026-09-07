package com.kk.stumanager.module.aid.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 资助项目创建/编辑入参。
 * 【金额契约】@DecimalMin("0.01") 必须为正；@Digits(integer=8, fraction=2)
 * 与数据库 DECIMAL(10,2) 两端同守一条契约——超限在请求期就拦下，不进库。
 */
@Data
public class AidFundItemCreate {

    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称最长 100 个字符")
    private String itemName;

    @NotBlank(message = "项目类型不能为空")
    @Size(max = 50, message = "项目类型最长 50 个字符")
    private String fundType;

    @NotBlank(message = "学年不能为空")
    @Size(max = 20, message = "学年最长 20 个字符")
    private String academicYear;

    @NotNull(message = "名额不能为空")
    @Min(value = 0, message = "名额不能为负数")
    @Max(value = 100000, message = "名额最大 100000")
    private Integer quota;

    @NotNull(message = "人均金额不能为空")
    @DecimalMin(value = "0.01", message = "人均金额必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "金额整数最多 8 位、小数最多 2 位")
    private BigDecimal amount;

    /** 所需困难等级（字典编码；null=不限） */
    @Size(max = 50, message = "困难等级编码最长 50 个字符")
    private String difficultyLevel;

    @NotNull(message = "申请开始日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "申请截止日期不能为空")
    private LocalDate endDate;

    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
