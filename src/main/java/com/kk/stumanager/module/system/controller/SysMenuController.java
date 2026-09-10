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
 * 菜单树查询、角色已分配菜单回显、覆盖式分配权限。
 */
@Slf4j
@RestController
@RequestMapping("/system/menu")
public class SysMenuController {

    private final SysMenuService sysMenuService;

    public SysMenuController(SysMenuService sysMenuService) {
        this.sysMenuService = sysMenuService;
    }

    /**
     * 查询菜单树
     *
     * 权限要求：需登录且拥有 system:role:assign 权限。
     *
     * @return 统一返回体；成功时 code=200 且 data 为 {@code SysMenuVO} 树形列表（节点字段 id/parentId/menuName/menuType/path/perms/sort/createTime，根节点 parentId=0，子节点递归嵌套在 children 中）
     * @apiNote GET /system/menu/tree（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @GetMapping("/tree")
    public Result<List<SysMenuVO>> tree(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询菜单树], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysMenuService.tree().stream().map(SysMenuVO::from).toList());
    }

    /**
     * 查询角色已分配的菜单 ID 集合
     *
     * 权限要求：需登录且拥有 system:role:assign 权限。授权页面勾选回显用。
     *
     * @param roleId 角色 ID（路径参数，必填）
     * @return 统一返回体；成功时 code=200 且 data 为菜单 ID 列表（如 [1,2,4]；角色未分配任何菜单时为空数组）
     * @apiNote GET /system/menu/role-menu/{roleId}（需登录且拥有 system:role:assign 权限）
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
     * 权限要求：需登录且拥有 system:role:assign 权限。覆盖式：先清空旧关联再写入新关联。
     *
     * @param roleId  角色 ID（路径参数，必填）
     * @param menuIds 菜单 ID 列表（JSON 请求体数组，必填且不能为空，覆盖式写入）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；菜单 ID 列表为空时 code=400（防误清空）
     * @apiNote PUT /system/menu/role-menu/{roleId}（需登录且拥有 system:role:assign 权限）
     */
    @SaCheckPermission("system:role:assign")
    @PutMapping("/role-menu/{roleId}")
    public Result<Void> assignRoleMenus(@PathVariable Long roleId, @RequestBody List<Long> menuIds, HttpServletRequest request) {
        log.info("用户[{}] 请求[为角色 id={} 分配菜单 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), roleId, menuIds, IPUtils.getClientIp(request));
        sysMenuService.assignMenus(roleId, menuIds);
        return Result.success();
    }
}