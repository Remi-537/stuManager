package com.kk.stumanager.common.security;

import cn.dev33.satoken.stp.StpInterface;
import com.kk.stumanager.module.system.entity.SysUser;
import com.kk.stumanager.module.system.mapper.SysUserMapper;
import com.kk.stumanager.module.system.service.SysMenuService;
import com.kk.stumanager.module.system.service.SysUserService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 权限数据源：告诉 Sa-Token「某个用户有哪些角色/权限」。
 *
 * <p>安全守卫（本课新增）：查询前先校验用户"活着"——
 * 被软删（deleted=1）或已物理删除的用户，角色与权限一律返回空集合。
 * 否则"软删前已登录"的用户会话仍能通过权限校验（关联表数据还在）。</p>
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;
    private final SysUserMapper sysUserMapper;   // 用 findByIdAny：软删用户也要查得到（才能判断他"已删"）

    public StpInterfaceImpl(SysUserService sysUserService,
                            SysMenuService sysMenuService,
                            SysUserMapper sysUserMapper) {
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = Long.valueOf(loginId.toString());
        if (!isUserAlive(userId)) {
            return List.of();   // 用户已删：权限归零（所有 @SaCheckPermission 端点 → 403）
        }
        return sysMenuService.findPermsByUserId(userId);
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = Long.valueOf(loginId.toString());
        if (!isUserAlive(userId)) {
            return List.of();   // 用户已删：角色归零
        }
        return sysUserService.findRoleCodes(userId);
    }

    /**
     * 用户是否"活着"：存在 且 未软删。
     * 用 findByIdAny（不过滤 deleted）——软删用户必须能被查到，
     * 然后由本方法明确拒绝，而不是"查无此人"的静默通过。
     */
    private boolean isUserAlive(Long userId) {
        try {
            SysUser user = sysUserMapper.findByIdAny(userId);
            return user != null && (user.getDeleted() == null || user.getDeleted() == 0);
        } catch (Exception e) {
            return false;   // 任何异常都按"不可用"处理（权限宁缺毋滥）
        }
    }
}
