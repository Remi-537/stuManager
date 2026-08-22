package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysRoleCreate;
import com.kk.stumanager.module.system.service.SysRoleService;
import com.kk.stumanager.module.system.vo.SysRoleVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色管理接口
 *
 * <p>提供角色列表、详情、新增、修改、删除等接口（需拥有对应权限）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/system/role")
public class SysRoleController {

    private final SysRoleService sysRoleService;

    public SysRoleController(SysRoleService sysRoleService) {
        this.sysRoleService = sysRoleService;
    }

    /**
     * 查询所有角色
     *
     * @return 统一返回体，data 为角色列表（按排序）
     * @apiNote GET /api/system/role/list（需登录且拥有 system:role:list 权限）
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/list")
    public Result<List<SysRoleVO>> list(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色列表], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysRoleService.findAll().stream().map(SysRoleVO::from).toList());
    }

    /**
     * 按 ID 查询角色
     *
     * @param id 角色 ID
     * @return 统一返回体，data 为角色信息；不存在时 code=404
     * @apiNote GET /api/system/role/{id}（需登录且拥有 system:role:list 权限）
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/{id}")
    public Result<SysRoleVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysRoleVO.from(sysRoleService.findById(id)));
    }

    /**
     * 新增角色
     *
     * @param dto 角色入参（编码 + 名称）
     * @return 统一返回体，data 为新角色 ID
     * @apiNote POST /api/system/role（需登录且拥有 system:role:add 权限）
     */
    @SaCheckPermission("system:role:add")
    @OperationLog(module = "角色管理", action = "新增角色")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysRoleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增角色 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getRoleCode(), IPUtils.getClientIp(request));
        return Result.success(sysRoleService.create(dto));
    }

    /**
     * 修改角色
     *
     * @param id  角色 ID
     * @param dto 角色入参（编码不可修改）
     * @return 统一返回体
     * @apiNote PUT /api/system/role/{id}（需登录且拥有 system:role:update 权限）
     */
    @SaCheckPermission("system:role:update")
    @OperationLog(module = "角色管理", action = "修改角色")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SysRoleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除角色
     *
     * @param id 角色 ID
     * @return 统一返回体
     * @apiNote DELETE /api/system/role/{id}（需登录且拥有 system:role:delete 权限）
     */
    @SaCheckPermission("system:role:delete")
    @OperationLog(module = "角色管理", action = "删除角色")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.delete(id);
        return Result.success();
    }
}
