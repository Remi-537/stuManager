package com.kk.stumanager.modules.aid.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 资助申请入参。
 * 学生只传"申请哪个项目 + 理由"——金额与困难等级由 Service 从项目/认定结果快照而来，
 * 前端传了也不信（防篡改）。
 */
@Data
public class AidApplicationCreate {

    /** 资助项目 ID（必填，取值 ≥1，项目须为"报名中"且在申请窗口期内） */
    /** 业务字段：fundItemId */
    @NotNull(message = "资助项目不能为空")
    private Long fundItemId;

    /** 申请理由（必填，≤1000 字符） */
    /** 失败原因 */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 1000, message = "申请理由最长 1000 个字符")
    private String reason;
}
