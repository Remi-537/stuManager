package com.kk.stumanager.module.aid.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 困难认定申请入参。
 * 学生只填理由——level/status 由评审回填，入参不给前端任何可篡改字段。
 */
@Data
public class AidDifficultyApplyCreate {

    @NotBlank(message = "申请理由不能为空")
    @Size(max = 1000, message = "申请理由最长 1000 个字符")
    private String reason;
}
