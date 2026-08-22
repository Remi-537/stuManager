package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.entity.SysMenu;
import com.kk.stumanager.module.system.service.SysMenuService;
import com.kk.stumanager.module.system.vo.SysMenuVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 菜单权限接口
 *
 * <p>提供菜单树、角色已分配菜单、覆盖式分配权限等接口（需拥有对应权限）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/system/menu")
public class SysMenuController {

    private final SysMenuService sysMenuService;

    public SysMenuController(SysMenuService sysMenuService) {
        this.sysMenuService = sysMenuService;
    }

    /**
     * 获取菜单树
     *
     * @return 菜单树列表
     * @apiNote GET /api/system/menu/tree（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @GetMapping("/tree")
    public Result<List<SysMenuVO>> tree(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询菜单树], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        // 实体不出网：树整体转 VO（children 递归转换）
        return Result.success(sysMenuService.tree().stream().map(SysMenuVO::from).toList());
    }

    /**
     * 获取角色已分配的菜单ID集合
     *
     * @param roleId 角色ID
     * @return 菜单ID列表
     * @apiNote GET /api/system/menu/role-menu/{roleId}（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @GetMapping("/role-menu/{roleId}")
    public Result<List<Long>> roleMenuIds(@PathVariable Long roleId, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色 id={} 已分配菜单], IP地址为 {}", StpUtil.getLoginIdAsString(), roleId, IPUtils.getClientIp(request));
        return Result.success(sysMenuService.findMenuIdsByRoleId(roleId));
    }

    /**
     * 覆盖式分配角色权限
     *
     * @param roleId  角色ID
     * @param menuIds 菜单ID列表
     * @return 操作结果
     * @apiNote PUT /api/system/menu/role-menu/{roleId}（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @PutMapping("/role-menu/{roleId}")
    public Result<Void> assignRoleMenus(@PathVariable Long roleId, @RequestBody List<Long> menuIds, HttpServletRequest request) {
        log.info("用户[{}] 请求[为角色 id={} 分配菜单 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), roleId, menuIds, IPUtils.getClientIp(request));
        sysMenuService.assignMenus(roleId, menuIds);
        return Result.success();
    }
}
