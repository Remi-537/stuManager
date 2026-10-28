package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.entity.SysRole;

import java.util.List;
import com.kk.stumanager.common.result.PageResult;

/**
 * 角色业务接口。
 */
public interface SysRoleService {

    /** 全部角色（按排序） */
    List<SysRole> findAll();

    /** 按 ID 查询角色；不存在抛 404 */
    SysRole findById(Long id);

    /** 新增角色（dto.menuIds 非空时一并写入角色-菜单授权，与角色行同事务） */
    Long create(SysRoleCreate dto);

    /** 修改角色（编码不可改；dto.menuIds 非空时覆盖式更新菜单授权，为空则保持原关联） */
    void update(Long id, SysRoleCreate dto);

    /** 删除角色（逻辑删除：deleted=1，权限查询自动过滤） */
    void delete(Long id);

    /** 彻底删除角色（物理删除，无需先软删；连同用户-角色关联清理） */
    void deleteHard(Long id);

    /** 某用户拥有的角色 */
    List<SysRole> findRolesByUserId(Long userId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的记录 */
    PageResult<SysRole> recyclePage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restore(Long id);

}