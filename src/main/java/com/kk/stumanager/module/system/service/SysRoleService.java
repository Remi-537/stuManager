package com.kk.stumanager.module.system.service;

import com.kk.stumanager.module.system.dto.SysRoleCreate;
import com.kk.stumanager.module.system.entity.SysRole;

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

    /** 删除角色（连同用户-角色关联） */
    void delete(Long id);

    /** 某用户拥有的角色 */
    List<SysRole> findRolesByUserId(Long userId);
}
