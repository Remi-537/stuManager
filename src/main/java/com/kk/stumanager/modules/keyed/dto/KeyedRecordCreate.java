package com.kk.stumanager.modules.keyed.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 跟踪帮扶记录入参
 *
 * 帮扶人由登录态推导，不由前端传；仅"在档"档案可追加记录（append-only 时间线）。
 */
@Data
public class KeyedRecordCreate {

    /** 重点档案ID（必填，≥1；须为在档状态） */
    /** 业务字段：keyedId */
    @NotNull(message = "重点档案不能为空")
    @Min(value = 1, message = "重点档案不合法")
    private Long keyedId;

    /** 帮扶时间（必填，格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：recordTime */
    @NotNull(message = "帮扶时间不能为空")
    private LocalDateTime recordTime;

    /** 帮扶内容（必填，最长 1000 个字符） */
    /** 业务字段：content */
    @NotBlank(message = "帮扶内容不能为空")
    @Size(max = 1000, message = "帮扶内容最长 1000 个字符")
    private String content;

    /** 帮扶效果（可空，最长 500 个字符） */
    /** 业务字段：effect */
    @Size(max = 500, message = "帮扶效果最长 500 个字符")
    private String effect;
}
