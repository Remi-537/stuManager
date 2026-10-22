package com.kk.stumanager.modules.aid.dto;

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
 * 金额必须为正，整数最多 8 位、小数最多 2 位，超限在请求期即拦下。
 */
@Data
public class AidFundItemCreate {

    /** 项目名称（必填，≤100 字符） */
    /** 业务字段：itemName */
    @NotBlank(message = "项目名称不能为空")
    @Size(max = 100, message = "项目名称最长 100 个字符")
    private String itemName;

    /** 项目类型（必填，字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款，≤50 字符） */
    /** 业务字段：fundType */
    @NotBlank(message = "项目类型不能为空")
    @Size(max = 50, message = "项目类型最长 50 个字符")
    private String fundType;

    /** 学年（必填，如 2025-2026，≤20 字符） */
    /** 业务字段：academicYear */
    @NotBlank(message = "学年不能为空")
    @Size(max = 20, message = "学年最长 20 个字符")
    private String academicYear;

    /** 主办学院（可空：院长/书记/辅导员自动本院；admin 必传，否则 400） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 名额（必填，取值 0~100000 的整数） */
    /** 业务字段：quota */
    @NotNull(message = "名额不能为空")
    @Min(value = 0, message = "名额不能为负数")
    @Max(value = 100000, message = "名额最大 100000")
    private Integer quota;

    /** 人均金额/元（必填，必须 >0；整数最多 8 位、小数最多 2 位） */
    /** 业务字段：amount */
    @NotNull(message = "人均金额不能为空")
    @DecimalMin(value = "0.01", message = "人均金额必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "金额整数最多 8 位、小数最多 2 位")
    private BigDecimal amount;

    /** 所需困难等级（可空，字典 difficulty_level：special特别困难/comparative比较困难/general一般困难；null=不限，≤50 字符） */
    /** 业务字段：difficultyLevel */
    @Size(max = 50, message = "困难等级编码最长 50 个字符")
    private String difficultyLevel;

    /** 申请开始日期（必填，格式 yyyy-MM-dd） */
    /** 业务字段：startDate */
    @NotNull(message = "申请开始日期不能为空")
    private LocalDate startDate;

    /** 申请截止日期（必填，格式 yyyy-MM-dd，不能早于 startDate） */
    /** 业务字段：endDate */
    @NotNull(message = "申请截止日期不能为空")
    private LocalDate endDate;

    /** 备注（可空，≤500 字符） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
