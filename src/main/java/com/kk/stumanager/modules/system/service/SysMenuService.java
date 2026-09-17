package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.entity.SysMenu;
import java.util.List;

/**
 * 菜单权限业务接口。
 *
 * 三个核心约定：
 * - 树组装在 Service 完成：一次查询拿全量，内存里拼父子关系（比递归查库高效）；
 * - 分配权限是「覆盖式」：先清空角色旧菜单再插新菜单（@Transactional 保证原子）；
 * - 权限标识查询是 Sa-Token（StpInterface）的数据源。
 */
public interface SysMenuService {

    /** 菜单树：查一次库，内存组装成嵌套结构（授权页面/前端导航用） */
    List<SysMenu> tree();

    /** 某角色已分配的菜单 ID 集合（授权页面回显勾选用） */
    List<Long> findMenuIdsByRoleId(Long roleId);

    /** 覆盖式分配权限：清空旧菜单 → 插入新菜单（事务内两步） */
    void assignMenus(Long roleId, List<Long> menuIds);

    /** 某用户的权限标识集合：用户→角色→菜单三级关联去重（StpInterface 数据源） */
    List<String> findPermsByUserId(Long userId);

    /** 某角色的菜单列表（角色详情展示用） */
    List<SysMenu> findMenusByRoleId(Long roleId);


    /** 权限标识集合（整改 L-04）：含用户存活校验，一次查询完成（StpInterface 数据源） */
    List<String> findPermsByUserIdAlive(Long userId);

    /** 角色编码集合（整改 L-04）：含用户存活校验，一次查询完成 */
    List<String> findRoleCodesByUserIdAlive(Long userId);
}