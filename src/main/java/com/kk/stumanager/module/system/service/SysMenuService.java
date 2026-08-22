package com.kk.stumanager.module.system.service;

import com.kk.stumanager.module.system.entity.SysMenu;
import java.util.List;

/**
 * 菜单权限业务接口。
 *
 * <p>三个核心约定：</p>
 * <ul>
 *   <li>树组装在 Service 完成：一次查询拿全量，内存里拼父子关系（比递归查库高效）；</li>
 *   <li>分配权限是「覆盖式」：先清空角色旧菜单再插新菜单（@Transactional 保证原子）；</li>
 *   <li>权限标识查询是 Sa-Token（StpInterface）的数据源。</li>
 * </ul>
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

}
