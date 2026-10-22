package com.kk.stumanager.modules.disc.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 处分决定入参。
 *
 * discLevel 取值 1~5 由注解校验；validPeriod 不传表示无期限（如开除学籍）。
 */
@Data
public class DiscDecisionCreate {

    /** 处分级别（必填：1警告 2严重警告 3记过 4留校察看 5开除学籍） */
    /** 业务字段：discLevel */
    @NotNull(message = "处分级别不能为空")
    @Min(value = 1, message = "处分级别只能为 1~5")
    @Max(value = 5, message = "处分级别只能为 1~5")
    private Integer discLevel;

    /** 处分决定文号（必填，≤50 字符） */
    /** 业务字段：decisionNo */
    @NotBlank(message = "处分文号不能为空")
    @Size(max = 50, message = "处分文号最长 50 个字符")
    private String decisionNo;

    /** 决定日期（必填，格式 yyyy-MM-dd） */
    /** 业务字段：decisionDate */
    @NotNull(message = "决定日期不能为空")
    private LocalDate decisionDate;

    /** 处分期限/月（可空，1~120；开除学籍可不传，表示无期限） */
    /** 业务字段：validPeriod */
    @Min(value = 1, message = "处分期限至少 1 个月")
    @Max(value = 120, message = "处分期限最长 120 个月")
    private Integer validPeriod;

    /** 备注（可空，≤500 字符） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
