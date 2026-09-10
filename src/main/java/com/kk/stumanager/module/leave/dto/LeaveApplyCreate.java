package com.kk.stumanager.module.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 提交请假申请入参。
 *
 * 本课知识点（校验分层）：
 * DTO 校验注解只管"格式对不对"（非空、长度、必填）——
 * "合不合理"（结束时间是否晚于开始、类型在不在字典里、天数怎么算）是业务规则，放 Service。
 * 时间格式：LocalDateTime 按 ISO-8601 传，如 "2026-09-01T08:00:00"。
 */
@Data
public class LeaveApplyCreate {

    /** 请假类型（必填，≤50 字符；字典 leave_type：sick病假 / personal事假 / official公假） */
    @NotBlank(message = "请假类型不能为空")
    @Size(max = 50, message = "请假类型最长 50 个字符")
    private String leaveType;

    /** 请假开始时间（必填，ISO-8601，如 2026-09-01T08:00:00） */
    @NotNull(message = "请假开始时间不能为空")
    private LocalDateTime startTime;

    /** 请假结束时间（必填，ISO-8601，如 2026-09-03T18:00:00；须晚于 startTime，否则 code=400） */
    @NotNull(message = "请假结束时间不能为空")
    private LocalDateTime endTime;

    /** 请假事由（必填，≤500 字符） */
    @NotBlank(message = "请假事由不能为空")
    @Size(max = 500, message = "请假事由最长 500 个字符")
    private String reason;
}
