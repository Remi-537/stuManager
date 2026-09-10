package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色实体：与 sys_role 表一一对应。
 *
 * RBAC 模型：用户 -> 角色 -> 权限，角色是权限的集合载体。
 * 权限边界：admin 只做系统管理不参与业务；实际业务权限最大到 dean（院长）。
 *
 * roleCode 取值：admin管理员/dean院长/secretary学工书记/counselor辅导员/student_admin学生管理员/student学生。
 */
@Data
public class SysRole {

    /** 主键 ID */
    private Long id;

    /** 角色编码（唯一，6 个固定值，取值见类注释） */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}