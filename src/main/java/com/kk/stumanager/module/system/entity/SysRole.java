package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色实体：与 sys_role 表一一对应。
 * RBAC 模型：用户 -> 角色 -> 权限。角色是权限的集合载体，
 * 6 个固定角色见 01 架构文档 8.1 节。
 * 权限边界：admin 只做系统管理不参与业务；实际业务权限最大到 dean（院长）。
 */
@Data
public class SysRole {

    /** 主键 ID */
    private Long id;

    /** 角色编码（唯一）：admin/dean/secretary/counselor/student_admin/student */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0 正常，1 停用 */
    private Integer status;

    /** 逻辑删除：0 正常，1 已删除 */
    private Integer deleted;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}