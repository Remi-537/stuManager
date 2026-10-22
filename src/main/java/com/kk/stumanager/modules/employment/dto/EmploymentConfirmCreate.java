package com.kk.stumanager.modules.employment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 就业升学确认入参（辅导员）
 *
 * 确认通过无须原因；驳回须写明原因。
 */
@Data
public class EmploymentConfirmCreate {

    /** 是否通过：true=确认通过，false=驳回 */
    /** 业务字段：approved */
    @NotNull(message = "请选择确认或驳回")   // 第 41 课：漏了它，body {} 会在 Service 拆箱时 NPE→500（应为 400）
    private Boolean approved;

    /** 驳回原因（驳回时必填，最长 500 个字符） */
    /** 业务字段：rejectReason */
    @Size(max = 500, message = "驳回原因最长 500 个字符")
    private String rejectReason;
}
