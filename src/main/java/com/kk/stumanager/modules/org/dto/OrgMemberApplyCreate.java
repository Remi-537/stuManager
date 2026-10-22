package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交入社/任职申请入参
 *
 * 申请人由登录态推导（学生档案），前端不传；
 * 入社：目标组织不能是在册组织；任职：申请人须已在该组织在册，targetRole 必填（1/2/3）。
 */
@Data
public class OrgMemberApplyCreate {

    /** 申请类型：1入社 2任职（必填） */
    /** 业务字段：applyType */
    @NotNull(message = "请选择申请类型")
    @Min(value = 1, message = "申请类型只能为 1~2")
    @Max(value = 2, message = "申请类型只能为 1~2")
    private Integer applyType;

    /** 目标组织 ID（必填；入社可选喜欢的部门） */
    /** 业务字段：unitId */
    @NotNull(message = "请选择组织")
    private Long unitId;

    /** 任职申请必填：1正职 2副职 3团委副书记（入社不传） */
    /** 业务字段：targetRole */
    @Min(value = 1, message = "任职身份只能为 1~3")
    @Max(value = 3, message = "任职身份只能为 1~3")
    private Integer targetRole;

    /** 申请理由（必填，≤500 字） */
    /** 失败原因 */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 500, message = "申请理由最长 500 字")
    private String reason;
}
