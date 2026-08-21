package com.kk.stumanager.common.security;

import cn.dev33.satoken.stp.StpInterface;
import com.kk.stumanager.module.system.service.SysMenuService;
import com.kk.stumanager.module.system.service.SysUserService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 权限数据源：告诉 Sa-Token「某个用户有哪些角色/权限」。
 *
 * <p>核心理解：Sa-Token 只管登录态维护和注解拦截，
 * 但"这个用户是什么角色、有哪些权限"它并不知道——这是业务数据，
 * 必须由你实现 StpInterface 接口告诉它。
 * 实现了这个 Bean 之后，@SaCheckRole / @SaCheckPermission 才能生效。</p>
 *
 * <p>Sa-Token 自动识别：只要项目里有一个实现 StpInterface 的 Bean，
 * 调用 @SaCheckRole 等注解时就会自动调用这里的方法去查数据和比对。</p>
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;

    public StpInterfaceImpl(SysUserService sysUserService, SysMenuService sysMenuService) {
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
    }

    /**
     * 返回某用户的权限标识集合（按钮级权限）
     *
     * <p>第 6 课已实现：用户 → 角色 → 菜单三级关联，汇总去重后的权限标识。</p>
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = Long.valueOf(loginId.toString());
        return sysMenuService.findPermsByUserId(userId);
    }

    /**
     * 返回某用户的角色编码集合：sys_user_role → sys_role.role_code
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = Long.valueOf(loginId.toString());
        return sysUserService.findRoleCodes(userId);
    }
}
