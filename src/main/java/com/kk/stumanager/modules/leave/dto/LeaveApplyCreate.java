package com.kk.stumanager.modules.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 提交请假申请入参。
 *
 * 字段注解只校验格式（非空、长度）；业务规则（结束时间须晚于开始时间、类型须在字典内、天数计算）由 Service 校验。
 * 时间按 ISO-8601 传，如 "2026-09-01T08:00:00"。
 */
@Data
public class LeaveApplyCreate {

    /** 请假类型（必填，字典：sick病假/personal事假/official公假） */
    /** 业务字段：leaveType */
    @NotBlank(message = "请假类型不能为空")
    @Size(max = 50, message = "请假类型最长 50 个字符")
    private String leaveType;

    /** 请假开始时间（必填，ISO-8601） */
    /** 业务字段：startTime */
    @NotNull(message = "请假开始时间不能为空")
    private LocalDateTime startTime;

    /** 请假结束时间（必填，ISO-8601，须晚于开始时间） */
    /** 业务字段：endTime */
    @NotNull(message = "请假结束时间不能为空")
    private LocalDateTime endTime;

    /** 请假事由（必填，≤500 字符） */
    /** 失败原因 */
    @NotBlank(message = "请假事由不能为空")
    @Size(max = 500, message = "请假事由最长 500 个字符")
    private String reason;
}
