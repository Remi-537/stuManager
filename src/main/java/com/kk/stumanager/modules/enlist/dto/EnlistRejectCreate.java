package com.kk.stumanager.modules.enlist.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 应征驳回入参
 *
 * 驳回必须写明原因，站内消息会同步给学生。
 */
@Data
public class EnlistRejectCreate {

    /** 驳回原因（必填，最长 500 个字符） */
    /** 业务字段：rejectReason */
    @NotBlank(message = "驳回原因不能为空")
    @Size(max = 500, message = "驳回原因最长 500 个字符")
    private String rejectReason;
}
