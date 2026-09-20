package com.kk.stumanager.modules.leave.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假审批层级配置（第 57 课：多层级可配置）。
 *
 * 【语义】level_no 越小越先审批：
 *   - role_codes：本级由哪些**角色**审批（逗号分隔编码）；
 *   - max_days  ：本级负责的最大请假天数 —— 超过则转下一级；NULL 表示不设上限（只能是最后一级）。
 *
 * 由管理员在「系统管理 → 请假流程配置」维护（覆盖式保存）。
 */
@Data
public class LeaveFlowLevel {

    /** 主键 */
    private Long id;

    /** 级别序号 1..N（连续） */
    private Integer levelNo;

    /** 本级审批角色编码（逗号分隔，如 counselor,dean） */
    private String roleCodes;

    /** 本级负责的天数上限；null = 不设上限（最后一级） */
    private BigDecimal maxDays;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
