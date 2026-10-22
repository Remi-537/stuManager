package com.kk.stumanager.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 角色新增/修改入参。
 * 注意：修改时 role_code 不允许变更（角色编码是身份标识，只增不改）；
 * menuIds 可空——传了就顺带把菜单权限一次配好（第 44 课：新增角色直接授权），不传则不动原有关联。
 */
@Data
public class SysRoleCreate {

    /** 角色编码（必填，2~50 位，未删除记录内唯一，软删后可复用；修改接口不参与变更） */
    /** 业务字段：roleCode */
    @NotBlank(message = "角色编码不能为空")
    @Size(min = 2, max = 50, message = "角色编码长度需在 2~50 之间")
    private String roleCode;

    /** 角色名称（必填） */
    /** 业务字段：roleName */
    @NotBlank(message = "角色名称不能为空")
    private String roleName;

    /** 显示排序（可空，默认 0，值越小越靠前） */
    /** 显示顺序 */
    private Integer sort;

    /** 状态：0 正常，1 停用（可空，默认 0） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 备注（可空） */
    /** 备注 */
    private String remark;

    /** 菜单 ID 集合（可空）。传了则覆盖式授权；为空则保持该角色原有菜单权限不变 */
    /** 业务字段：menuIds */
    private List<Long> menuIds;
}
