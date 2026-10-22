package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 系统参数新增/编辑入参
 *
 * 新增与修改共用；编辑时 configKey 不可修改（它是被业务引用的键）。
 */
@Data
public class SysConfigCreate {

    /** 参数键：必填，2~50 位，全局唯一（如 system.name）；修改时不可变更 */
    /** 业务字段：configKey */
    @NotBlank(message = "参数键不能为空")
    @Size(min = 2, max = 50, message = "参数键长度需在 2~50 之间")
    private String configKey;

    /** 参数值：必填，≤500 字（允许空字符串，但不能不传或传 null） */
    /** 业务字段：configValue */
    @NotBlank(message = "参数值不能为空")
    private String configValue;

    /** 备注：可空，≤255 字，说明参数用途 */
    /** 备注 */
    private String remark;
}
