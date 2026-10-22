package com.kk.stumanager.modules.leave.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 审批层级响应模型（配置页回显 + 审批页页签 + 流程图）。
 *
 * roleCodes 给配置页勾选框用（编码），roleText/levelText 给展示用（文案，来自 sys_role.role_name）。
 */
@Data
public class LeaveFlowLevelVO {

    /** 级别序号 1..N */
    /** 业务字段：levelNo */
    private Integer levelNo;

    /** 本级角色编码列表 */
    /** 业务字段：roleCodes */
    private List<String> roleCodes;

    /** 本级角色名称（顿号分隔，如 辅导员） */
    /** 业务字段：roleText */
    private String roleText;

    /** 级别文案（如 第1级 · 辅导员） */
    /** 业务字段：levelText */
    private String levelText;

    /** 本级负责的天数上限；null = 不设上限 */
    /** 业务字段：maxDays */
    private BigDecimal maxDays;

    /** 备注 */
    /** 备注 */
    private String remark;
}
