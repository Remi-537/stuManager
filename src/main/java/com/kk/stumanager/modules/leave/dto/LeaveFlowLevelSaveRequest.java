package com.kk.stumanager.modules.leave.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/** 审批流程保存入参：一个有序的层级列表（覆盖式保存）。 */
@Data
public class LeaveFlowLevelSaveRequest {

    /** 请假流程层级配置列表 */
    @NotEmpty(message = "审批流程至少要有一个层级")
    @Valid
    private List<LeaveFlowLevelSave> levels;
}
