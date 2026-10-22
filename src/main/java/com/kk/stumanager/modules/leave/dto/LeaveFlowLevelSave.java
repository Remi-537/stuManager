package com.kk.stumanager.modules.leave.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单个审批层级的保存入参（第 57 课）。
 *
 * 级别序号不在这里：保存时按数组顺序重排为 1..N ——
 * 序号由服务端统一分配，避免前端传出空洞（1、3、7 这种）让流程断档。
 */
@Data
public class LeaveFlowLevelSave {

    /** 本级审批角色编码（必填，≥1 个） */
    /** 业务字段：roleCodes */
    @NotEmpty(message = "每级至少要选择一个审批角色")
    private List<String> roleCodes;

    /** 本级负责的天数上限；null = 不设上限（只能是最后一级） */
    /** 业务字段：maxDays */
    @DecimalMin(value = "0", message = "天数上限不能为负数")
    @DecimalMax(value = "30", message = "天数上限不能超过 30 天")
    private BigDecimal maxDays;

    /** 备注（可空，≤255 字） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 个字符")
    private String remark;
}
