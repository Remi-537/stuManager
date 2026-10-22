package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysRole;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统角色响应模型
 *
 * 系统维护模块角色出参 VO：实体不出网，用于角色列表与角色详情接口。
 */
@Data
public class SysRoleVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 角色编码：admin管理员/dean院长/secretary学工书记/counselor辅导员/student_admin学生管理员/student学生 */
    /** 业务字段：roleCode */
    private String roleCode;
    /** 角色名称 */
    /** 业务字段：roleName */
    private String roleName;
    /** 显示排序（列表按此升序） */
    /** 显示顺序 */
    private Integer sort;
    /** 状态：0正常 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 备注（可空） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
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
