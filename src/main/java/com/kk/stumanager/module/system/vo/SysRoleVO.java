package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysRole;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统角色响应模型
 *
 * <p>系统维护模块角色出参 VO：实体不出网，用于角色列表与角色详情接口。</p>
 */
@Data
public class SysRoleVO {

    /** 主键 ID（来自 sys_role.id，不会为 null） */
    private Long id;
    /** 角色编码（来自 sys_role.role_code，全局唯一，不会为 null）：admin管理员 / dean院长 / secretary学工书记 / counselor辅导员 / student_admin学生管理员 / student学生 */
    private String roleCode;
    /** 角色名称（来自 sys_role.role_name，不会为 null） */
    private String roleName;
    /** 显示排序（来自 sys_role.sort，不会为 null；列表按此升序） */
    private Integer sort;
    /** 状态：0正常 1停用（来自 sys_role.status，不会为 null） */
    private Integer status;
    /** 备注（来自 sys_role.remark，可为 null） */
    private String remark;
    /** 创建时间（来自 sys_role.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    /**
     * 实体 -> VO 转换
     */
    public static SysRoleVO from(SysRole role) {
        SysRoleVO vo = new SysRoleVO();
        BeanUtils.copyProperties(role, vo);
        return vo;
    }
}
