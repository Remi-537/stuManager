package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 字典类型新增/修改入参
 *
 * 新增与修改共用；修改时字典编码不可变更。
 */
@Data
public class SysDictTypeCreate {

    /** 字典编码：必填，2~50 位，全局唯一（如 gender / leave_type）；创建后不可修改 */
    /** 业务字段：dictCode */
    @NotBlank(message = "字典编码不可为空")
    @Size(min = 2, max = 50, message = "字典编码长度需在 2~50 之间")
    private String dictCode;

    /** 字典名称：必填，≤100 字，展示用名称（如 性别） */
    /** 业务字段：dictName */
    @NotBlank(message = "字典名称不可为空")
    private String dictName;

    /** 备注：可空，≤255 字，类型用途说明 */
    /** 备注 */
    private String remark;

    /** 状态：可空，不传默认 0；取值 0 正常 / 1 停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

}
