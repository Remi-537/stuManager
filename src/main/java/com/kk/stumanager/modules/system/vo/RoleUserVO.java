package com.kk.stumanager.modules.system.vo;

import lombok.Data;

/**
 * 「角色 → 用户」反查结果（含角色名）。
 *
 * 用途：请假流程图要显示"有权限审批人的名字"——按配置的审批角色 + 数据范围
 * （本院/本班/全量）反查出具体人员，而不是给前端一个角色编码让它自己翻译。
 *
 * roleName 直接来自 sys_role.role_name（文案出库，不在 Java 里硬编码中文角色名）。
 */
@Data
public class RoleUserVO {

    /** 用户ID（→ sys_user.id） */
    /** 业务字段：userId */
    private Long userId;

    /** 用户姓名（sys_user.real_name） */
    /** 业务字段：realName */
    private String realName;

    /** 归属学院ID（可为 null，如部分管理员账号） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 角色编码（如 counselor） */
    /** 业务字段：roleCode */
    private String roleCode;

    /** 角色名称（如 辅导员，来自 sys_role.role_name） */
    /** 业务字段：roleName */
    private String roleName;
}
