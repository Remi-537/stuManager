package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.entity.SysRole;

import java.util.List;

/**
 * 角色业务接口。
 */
public interface SysRoleService {

    /** 全部角色（按排序） */
    List<SysRole> findAll();

    /** 按 ID 查询角色；不存在抛 404 */
    SysRole findById(Long id);

    /** 新增角色 */
    Long create(SysRoleCreate dto);

    /** 修改角色（编码不可改） */
    void update(Long id, SysRoleCreate dto);

    /** 删除角色（软删除：deleted=1，权限查询自动过滤） */
    void delete(Long id);

    /** 彻底删除角色（物理删除，无需先软删；连同用户-角色关联清理） */
    void deleteHard(Long id);

    /** 某用户拥有的角色 */
    List<SysRole> findRolesByUserId(Long userId);
}
