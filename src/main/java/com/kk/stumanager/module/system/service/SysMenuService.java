package com.kk.stumanager.module.system.service;

import com.kk.stumanager.module.system.entity.SysMenu;
import java.util.List;

/**
 * 菜单权限业务接口。
 *
 * <p>第 6 课知识点：
 * 1. 树组装发生在 Service（查一次库，内存拼树——比递归查库高效得多）；
 * 2. 分配权限是「覆盖式」：先清空角色旧菜单，再插入新菜单（两步 @Transactional）；
 * 3. 权限标识查询供 StpInterface 使用（第 5 课它返回空集合，步骤 5 换这里）。
 *
 * 你的任务：声明下面 5 个方法（方法注释即需求说明），然后写实现。
 */
public interface SysMenuService {

    /** 菜单树（供授权页面/前端导航） */
    // TODO: List<SysMenu> tree();
    List<SysMenu> tree();

    /** 某角色已分配的菜单 ID 集合（授权页面回显勾选） */
    // TODO: List<Long> findMenuIdsByRoleId(Long roleId);
    List<Long> findMenuIdsByRoleId(Long roleId);

    /** 覆盖式分配：角色先清空旧菜单，再勾选新菜单 */
    // TODO: void assignMenus(Long roleId, List<Long> menuIds);
    void assignMenus(Long roleId, List<Long> menuIds);

    /** 某用户的权限标识集合（StpInterface 数据源） */
    // TODO: List<String> findPermsByUserId(Long userId);
    List<String> findPermsByUserId(Long userId);

    /** 某角色的菜单列表（角色详情用） */
    // TODO: List<SysMenu> findMenusByRoleId(Long roleId);
    List<SysMenu> findMenusByRoleId(Long roleId);

}