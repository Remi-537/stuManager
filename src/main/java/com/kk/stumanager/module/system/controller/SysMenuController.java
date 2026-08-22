package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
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
 * 系统维护/菜单权限
 *
 * @module 学工管理系统
 *
 * <p>菜单树查询、角色已分配菜单回显、覆盖式分配权限。</p>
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
     * <p>权限要求：需登录且拥有 system:role:assign 权限。</p>
     *
     * @return 统一返回体，data 为 {@code SysMenuVO} 树形列表（根节点 children 递归嵌套）
     * @apiNote GET /api/system/menu/tree（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @GetMapping("/tree")
    public Result<List<SysMenuVO>> tree(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询菜单树], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysMenuService.tree().stream().map(SysMenuVO::from).toList());
    }

    /**
     * 获取角色已分配的菜单 ID 集合
     *
     * <p>权限要求：需登录且拥有 system:role:assign 权限。授权页面勾选回显用。</p>
     *
     * @param roleId 角色 ID
     * @return 统一返回体，data 为菜单 ID 列表（如 [1,2,4]）
     * @apiNote GET /api/system/menu/role-menu/{roleId}（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @GetMapping("/role-menu/{roleId}")
    public Result<List<Long>> roleMenuIds(@PathVariable Long roleId, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色 id={} 已分配菜单], IP地址为 {}", StpUtil.getLoginIdAsString(), roleId, IPUtils.getClientIp(request));
        return Result.success(sysMenuService.findMenuIdsByRoleId(roleId));
    }

    /**
     * 覆盖式分配角色菜单权限
     *
     * <p>权限要求：需登录且拥有 system:role:assign 权限。覆盖式：先清空旧关联再写入新关联。</p>
     *
     * @param roleId  角色 ID
     * @param menuIds 菜单 ID 列表（JSON 数组，非空）
     * @return 统一返回体（data 恒为 null）；menuIds 为空时 code=400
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
