package com.kk.stumanager.module.disc.dto;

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
 * 【知识点①】@Min/@Max 的"范围即业务契约"：
 *   discLevel 限定 1~5——DTO 注解是请求侧第一道闸，DiscLevel.of() 是服务端第二道闸，
 *   数据层（TINYINT 列）是最后一道兜底。三层防线各管一段，缺一层都可能进脏数据。
 *
 * 【知识点②】可空字段的语义（validPeriod）：
 *   "开除学籍无期限"用 null 表达——Java 里 null 不等于 0，
 *   null 是"没有值/不适用"，0 是"值为零"。业务上这两者含义不同，绝不能混用。
 */
@Data
public class DiscDecisionCreate {

    /** 处分级别（必填，取值：1警告 2严重警告 3记过 4留校察看 5开除学籍） */
    @NotNull(message = "处分级别不能为空")
    @Min(value = 1, message = "处分级别只能为 1~5")
    @Max(value = 5, message = "处分级别只能为 1~5")
    private Integer discLevel;

    /** 处分决定文号（必填，≤50 字符） */
    @NotBlank(message = "处分文号不能为空")
    @Size(max = 50, message = "处分文号最长 50 个字符")
    private String decisionNo;

    /** 决定日期（必填，格式 yyyy-MM-dd） */
    @NotNull(message = "决定日期不能为空")
    private LocalDate decisionDate;

    /** 处分期限/月（可空，取值 1~120；开除学籍可不传=NULL，表示无期限） */
    @Min(value = 1, message = "处分期限至少 1 个月")
    @Max(value = 120, message = "处分期限最长 120 个月")
    private Integer validPeriod;

    /** 备注（可空，≤500 字符） */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
