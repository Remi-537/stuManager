package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 角色新增/修改入参。
 * <p>注意：修改时 role_code 不允许变更（角色编码是身份标识，只增不改）。</p>
 */
@Data
public class SysRoleCreate {

    /** 角色编码（唯一） */
    @NotBlank(message = "角色编码不能为空")
    @Size(min = 2, max = 50, message = "角色编码长度需在 2~50 之间")
    private String roleCode;

    /** 角色名称 */
    @NotBlank(message = "角色名称不能为空")
    private String roleName;

    /** 显示排序（默认 0） */
    private Integer sort;

    /** 状态：0 正常，1 停用（默认 0） */
    private Integer status;

    /** 备注 */
    private String remark;
}
