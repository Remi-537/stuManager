package com.kk.stumanager.module.system.mapper;

import com.kk.stumanager.module.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 角色数据访问层（Mapper）。SQL 在 resources/mapper/SysRoleMapper.xml。
 */
@Mapper
public interface SysRoleMapper {

    List<SysRole> findAll();

    SysRole findById(Long id);

    int countByCode(String roleCode);

    int insert(SysRole role);

    int update(SysRole role);

    int deleteById(Long id);

    int deleteUserRoleByRoleId(Long roleId);

    /** 查询某用户拥有的角色列表（多表 JOIN） */
    List<SysRole> findRolesByUserId(Long userId);
}
