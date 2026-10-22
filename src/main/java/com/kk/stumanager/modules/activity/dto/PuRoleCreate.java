package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * PU 档位新增/编辑入参（第 60 课，管理员维护）。
 *
 * 分值口径与请假等模块一致：**0.5 步进、0~20**（0 = 不计分）。
 * 步进校验放在 Service（注解的 @DecimalMin/@DecimalMax 管不了"必须是 0.5 的倍数"）。
 */
@Data
public class PuRoleCreate {

    /** 角色编码（必填，小写字母/数字/下划线，≤30 字；入库口径，建立后不建议改） */
    /** 业务字段：roleCode */
    @NotBlank(message = "请填写角色编码")
    @Size(max = 30, message = "角色编码最长 30 字")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "角色编码只能是小写字母开头，含小写字母/数字/下划线")
    private String roleCode;

    /** 角色名称（必填，≤30 字，如"观众"） */
    /** 业务字段：roleName */
    @NotBlank(message = "请填写角色名称")
    @Size(max = 30, message = "角色名称最长 30 字")
    private String roleName;

    /** 默认 PU（必填，0~20，0.5 步进；0 = 不计分） */
    /** 业务字段：defaultPu */
    @NotNull(message = "请填写默认 PU 分值")
    @DecimalMin(value = "0", message = "PU 分值不能为负")
    @DecimalMax(value = "20", message = "PU 分值上限为 20")
    private BigDecimal defaultPu;

    /** 显示排序（可空，默认 0；越小越靠前） */
    /** 显示顺序 */
    private Integer sort;

    /** 状态：0启用 1停用（可空，默认 0 启用） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 备注（可空，≤255 字） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;
}
