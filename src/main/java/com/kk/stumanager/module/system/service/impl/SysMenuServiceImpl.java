package com.kk.stumanager.module.system.service.impl;

// TODO: import 需要的类（SysMenuMapper / SysMenuService / BusinessException / SysMenu / List / Map / ArrayList）
// @Service
// 构造器注入 SysMenuMapper

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.module.system.entity.SysMenu;
import com.kk.stumanager.module.system.mapper.SysMenuMapper;
import com.kk.stumanager.module.system.service.SysMenuService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单权限业务实现。
 *
 * <p>树组装算法（提示，你来实现）：
 * <pre>
 * Map<Long, SysMenu> map = 所有菜单转 Map（key=id）
 * List<SysMenu> roots = new ArrayList<>()
 * for (每个菜单 m) {
 *     if (m.parentId == 0) roots.add(m)
 *     else {
 *         SysMenu parent = map.get(m.parentId)
 *         if (parent != null) parent.getChildren().add(m)   // 挂到父节点
 *         else roots.add(m)                                  // 兜底：父不存在当根
 *     }
 * }
 * </pre>
 *
 * <p>assignMenus 提示（参照第 5 课 assignRoles 的模式）：
 * 1. @Transactional 包住
 * 2. menuIds 空校验（BusinessException("请至少选择一个菜单")）
 * 3. deleteByRoleId(roleId) → for 循环 insertRoleMenu(roleId, menuId)
 */
@Service
public class SysMenuServiceImpl implements SysMenuService {

    private final SysMenuMapper sysMenuMapper;

    public SysMenuServiceImpl(SysMenuMapper sysMenuMapper) {
        this.sysMenuMapper = sysMenuMapper;
    }

    @Override
    public List<SysMenu> tree() {
        List<SysMenu> all = sysMenuMapper.findAll();
        Map<Long, SysMenu> map = new HashMap<>();
        for (SysMenu m : all) { map.put(m.getId(), m); }
        List<SysMenu> roots = new ArrayList<>();
        for (SysMenu m : all) {
            if (m.getParentId() == 0L) {          // ① 填什么：判根的语义就是你注释里写的"parentId == 0"
                roots.add(m);
            } else {
                SysMenu parent = map.get(m.getParentId()); // ② 从 map 里找爹
                if (parent != null) {
                    parent.getChildren().add(m);              // ③ 挂到爹的 children 里
                } else {
                    roots.add(m);        // ④ 兜底：爹找不到（坏数据）→ 当根
                }
            }
        }
        return roots;
    }

    @Override
    public List<Long> findMenuIdsByRoleId(Long roleId) {
        return sysMenuMapper.findMenuIdsByRoleId(roleId);
    }

    @Override
    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        // 如果menuIds为空
        if(menuIds == null || menuIds.isEmpty()) {
            throw new BusinessException("请至少选择一个菜单");
        }
        sysMenuMapper.deleteByRoleId(roleId);
        for (Long menuId : menuIds) { sysMenuMapper.insertRoleMenu(roleId, menuId); }
    }

    @Override
    public List<String> findPermsByUserId(Long userId) {
        return sysMenuMapper.findPermsByUserId(userId);
    }

    @Override
    public List<SysMenu> findMenusByRoleId(Long roleId) {
        return sysMenuMapper.findMenusByRoleId(roleId);
    }
    // TODO: 按上面注释实现 5 个方法（tree / findMenuIdsByRoleId / assignMenus / findPermsByUserId / findMenusByRoleId）
}