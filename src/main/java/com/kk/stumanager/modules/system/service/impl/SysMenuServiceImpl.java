package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.cache.UserPermCache;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.system.entity.SysMenu;
import com.kk.stumanager.modules.system.mapper.SysMenuMapper;
import com.kk.stumanager.modules.system.service.SysMenuService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单权限业务实现。
 *
 * 树组装核心思路（内存拼树，O(n) 两遍循环）：
 * 第一遍把全部菜单放进 Map（key=id）做"编号→对象"索引；
 * 第二遍再走一次列表，逐个找爹挂到 children；parentId=0 的是根。
 */
@Service
public class SysMenuServiceImpl implements SysMenuService {

    private final SysMenuMapper sysMenuMapper;
    private final UserPermCache permCache;

    public SysMenuServiceImpl(SysMenuMapper sysMenuMapper, UserPermCache permCache) {
        this.sysMenuMapper = sysMenuMapper;
        this.permCache = permCache;
    }

    @Override
    public List<SysMenu> tree() {
        // —— 第一遍循环：建立 id → 菜单对象 的索引（之后 O(1) 找爹）——
        List<SysMenu> all = sysMenuMapper.findAll();        // 查全量（扁平列表）
        Map<Long, SysMenu> map = new HashMap<>();
        for (SysMenu m : all) {
            map.put(m.getId(), m);                           // 同一对象引用：后续挂子节点会同步生效
        }
        // —— 第二遍循环：逐个挂树 ——
        List<SysMenu> roots = new ArrayList<>();             // 根节点集合（最终返回它）
        for (SysMenu m : all) {
            if (m.getParentId() != null && m.getParentId() == 0L) {
                roots.add(m);                                // parentId=0 → 是根
            } else {
                SysMenu parent = map.get(m.getParentId());   // 从索引找爹
                if (parent != null) {
                    parent.getChildren().add(m);             // 挂到爹的 children（对象引用，处处同步）
                } else {
                    roots.add(m);                            // 兜底：爹不存在（坏数据）→ 当根处理
                }
            }
        }
        return roots;
    }

    @Override
    public List<Long> findMenuIdsByRoleId(Long roleId) {
        return sysMenuMapper.findMenuIdsByRoleId(roleId);    // 直接转发（授权回显）
    }

    @Override
    @Transactional    // 两步写操作：清空 + 重插，必须原子
    public void assignMenus(Long roleId, List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            throw new BusinessException("请至少选择一个菜单");   // 空勾选拒绝（防误清空）
        }
        sysMenuMapper.deleteByRoleId(roleId);                // 第一步：清空旧关联
        for (Long menuId : menuIds) {
            sysMenuMapper.insertRoleMenu(roleId, menuId);    // 第二步：逐条插入新关联
        }
        // 授权变更影响该角色全部持有者的权限 → 全量清角色/权限缓存
        permCache.evictAllUsers();
    }

    @Override
    public List<String> findPermsByUserId(Long userId) {
        // P1-2：登录响应与鉴权注解校验的高频聚合查询，走缓存（未命中回源后回填）
        List<String> cached = permCache.getPerms(userId);
        if (cached != null) {
            return cached;
        }
        List<String> perms = sysMenuMapper.findPermsByUserId(userId);
        permCache.putPerms(userId, perms);
        return perms;
    }

    @Override
    public List<SysMenu> findMenusByRoleId(Long roleId) {
        return sysMenuMapper.findMenusByRoleId(roleId);      // 转发（角色详情）
    }

    @Override
    public List<String> findPermsByUserIdAlive(Long userId) {
        // 与 findPermsByUserId 共用缓存键：对存活用户两条 SQL 口径等价（见 UserPermCache 说明）
        List<String> cached = permCache.getPerms(userId);
        if (cached != null) {
            return cached;
        }
        List<String> perms = sysMenuMapper.findPermsByUserIdAlive(userId);   // 整改 L-04：一次查询完成权限聚合 + 存活校验
        permCache.putPerms(userId, perms);
        return perms;
    }

    @Override
    public List<String> findRoleCodesByUserIdAlive(Long userId) {
        // 与 SysUserServiceImpl.findRoleCodes 共用缓存键（SQL 口径等价，见 UserPermCache 说明）
        List<String> cached = permCache.getRoles(userId);
        if (cached != null) {
            return cached;
        }
        List<String> roles = sysMenuMapper.findRoleCodesByUserIdAlive(userId); // 整改 L-04：一次查询完成角色聚合 + 存活校验
        permCache.putRoles(userId, roles);
        return roles;
    }
}