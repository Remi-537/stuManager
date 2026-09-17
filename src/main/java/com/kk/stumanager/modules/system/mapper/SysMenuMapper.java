package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 菜单权限数据访问层（Mapper）。SQL 在 resources/mapper/system/SysMenuMapper.xml。
 */
@Mapper
public interface SysMenuMapper {

    /** 查询全部菜单（树组装在 Service 层做） */
    List<SysMenu> findAll();

    /** 查询某用户拥有的全部权限标识（StpInterface 数据源） */
    List<String> findPermsByUserId(@Param("userId") Long userId);

    /** 查询角色已分配的菜单 ID 集合（授权回显用） */
    List<Long> findMenuIdsByRoleId(@Param("roleId") Long roleId);

    /** 清空角色的菜单关联（覆盖式分配第一步） */
    int deleteByRoleId(@Param("roleId") Long roleId);

    /** 插入一条角色-菜单关联（覆盖式分配第二步） */
    int insertRoleMenu(@Param("roleId") Long roleId, @Param("menuId") Long menuId);

    /** 查询某角色的菜单列表（角色详情用） */
    List<SysMenu> findMenusByRoleId(@Param("roleId") Long roleId);

    /**
     * 某用户的权限标识（整改 L-04）：把「用户是否存活」与「权限聚合」合成**一次查询**——
     * JOIN sys_user 并过滤 deleted=0，已删/不存在用户天然返回空集，省掉原先的额外一次 findByIdAny。
     */
    List<String> findPermsByUserIdAlive(@Param("userId") Long userId);

    /** 某用户的角色编码（整改 L-04）：同样合并「用户存活」校验，一次查询完成 */
    List<String> findRoleCodesByUserIdAlive(@Param("userId") Long userId);
}