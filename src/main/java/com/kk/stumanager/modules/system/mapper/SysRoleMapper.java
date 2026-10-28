package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 角色数据访问层（Mapper）。SQL 在 resources/mapper/system/SysRoleMapper.xml。
 */
@Mapper
public interface SysRoleMapper {

    /** 查询全部未删除角色（列表/分配角色下拉用） */
    List<SysRole> findAll();

    /** 按主键查询（只查未删除） */
    SysRole findById(Long id);

    /** 按主键查询（不限删除状态，彻底删除校验用） */
    SysRole findByIdAny(Long id);

    int countByCode(String roleCode);
    SysRole findActiveByCode(String roleCode);
    SysRole findActiveByCodeForShare(String roleCode);

    int insert(SysRole role);

    int update(SysRole role);

    /** 逻辑删除（deleted=1） */
    int softDeleteById(Long id);

    /** 物理删除（彻底删除用） */
    int deleteById(Long id);

    int deleteUserRoleByRoleId(Long roleId);

    /** 清理角色-菜单关联（彻底删除角色前调用；否则留下孤儿授权行） */
    int deleteRoleMenuByRoleId(Long roleId);

    /** 查询某用户拥有的角色列表（多表 JOIN） */
    List<SysRole> findRolesByUserId(Long userId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<SysRole> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
