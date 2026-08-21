package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysRole;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 角色出参 VO。
 */
@Data
public class SysRoleVO {

    private Long id;
    private String roleCode;
    private String roleName;
    private Integer sort;
    private Integer status;
    private String remark;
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
