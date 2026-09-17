package com.kk.stumanager.common.security;

import cn.dev33.satoken.stp.StpInterface;
import com.kk.stumanager.modules.system.service.SysMenuService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 权限数据源：告诉 Sa-Token「某个用户有哪些角色/权限」。
 *
 * 【整改 L-04】原实现每次校验要查两次库（先 findByIdAny 判存活、再聚合权限/角色）。
 * 现在把「用户存活」并入聚合 SQL（JOIN sys_user 并过滤 deleted=0）：
 *   - 已软删/不存在的用户 → 关联结果为空 → 权限与角色自动归零（守卫效果不变）；
 *   - 每次校验只查一次库，且不引入任何缓存，权限变更仍然即时生效（无陈旧窗口）。
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    private final SysMenuService sysMenuService;

    public StpInterfaceImpl(SysMenuService sysMenuService) {
        this.sysMenuService = sysMenuService;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return sysMenuService.findPermsByUserIdAlive(Long.valueOf(loginId.toString()));
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return sysMenuService.findRoleCodesByUserIdAlive(Long.valueOf(loginId.toString()));
    }
}
