package com.kk.stumanager.module.system.mapper;

import com.kk.stumanager.module.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;

import java.util.List;

/**
 * 菜单权限数据访问层（Mapper）：MyBatis 注解 SQL。
 *
 * <p>第 6 课知识点：
 * 1. 权限标识查询要三表 JOIN 去重（用户-角色-菜单）；
 * 2. 多参数方法必须 @Param 指定参数名（MyBatis 规则）；
 * 3. 覆盖式分配权限 = 先清空关联再插入（配合事务，事务在 Service 层加）。
 *
 * 你的任务：实现下面 6 个方法（SQL 提示已写在注释里）。
 */
@Mapper
public interface SysMenuMapper {

    /**
     * 查询全部菜单（按 parent_id、sort 排序，树组装在 Service 层做）
     *
     * 提示：SELECT id, parent_id, menu_name, menu_type, path, perms, sort, create_time
     *       FROM sys_menu ORDER BY parent_id ASC, sort ASC
     */
    @Select("SELECT id, parent_id, menu_name, menu_type, path, perms, sort, create_time " +
            "FROM sys_menu ORDER BY parent_id ASC, sort ASC")
    List<SysMenu> findAll();

    /**
     * 查询某用户拥有的全部权限标识（StpInterface 的数据源）
     * 提示：三表 JOIN + 去重 + 过滤空 perms：
     *   SELECT DISTINCT m.perms FROM sys_menu m
     *   JOIN sys_role_menu rm ON m.id = rm.menu_id
     *   JOIN sys_user_role ur ON rm.role_id = ur.role_id
     *   WHERE ur.user_id = #{userId} AND m.perms IS NOT NULL AND m.perms != ''
     */
    @Select("SELECT DISTINCT m.perms FROM sys_menu m " +
            "JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "JOIN sys_user_role ur ON rm.role_id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND m.perms IS NOT NULL AND m.perms != ''")
    List<String> findPermsByUserId(@Param("userId") Long userId);

    /**
     * 查询角色已分配的菜单 ID 集合（分配权限时回显勾选树用）
     * 提示：SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}
     */
    @Select("SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}")
    List<Long> findMenuIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 清空角色的菜单关联（覆盖式分配第一步）
     * 提示：DELETE FROM sys_role_menu WHERE role_id = #{roleId}
     */
    @Delete("DELETE FROM sys_role_menu WHERE role_id = #{roleId}")
    int deleteByRoleId(@Param("roleId") Long roleId);

    /**
     * 插入一条角色-菜单关联（覆盖式分配第二步；双参数必须 @Param）
     * 提示：INSERT INTO sys_role_menu (role_id, menu_id) VALUES (#{roleId}, #{menuId})
     */
    @Insert("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (#{roleId}, #{menuId})")
    int insertRoleMenu(@Param("roleId") Long roleId, @Param("menuId") Long menuId);

    /**
     * 查询某角色的菜单列表（角色详情 / 权限展示用）
     * 提示：SELECT m.id, ... FROM sys_menu m JOIN sys_role_menu rm ON m.id = rm.menu_id
     *       WHERE rm.role_id = #{roleId} ORDER BY m.sort ASC
     */
    @Select("SELECT m.id, m.parent_id, m.menu_name, m.menu_type, m.path, m.perms, m.sort, m.create_time " +
            "FROM sys_menu m " +
            "JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "WHERE rm.role_id = #{roleId} " +
            "ORDER BY m.sort ASC")
    List<SysMenu> findMenusByRoleId(@Param("roleId") Long roleId);
}