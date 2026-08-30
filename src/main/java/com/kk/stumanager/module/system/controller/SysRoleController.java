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
 * 系统维护/角色管理
 *
 * @module 学工管理系统
 *
 * 角色列表、详情、新增、修改、删除（软删除）、彻底删除。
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
     * 权限要求：需登录且拥有 system:role:list 权限。
     *
     * @return 统一返回体，data 为 {@code SysRoleVO} 列表（按排序升序）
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
     * 权限要求：需登录且拥有 system:role:list 权限。
     *
     * @param id 角色 ID
     * @return 统一返回体，data 为 {@code SysRoleVO}；角色不存在时 code=404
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
     * 权限要求：需登录且拥有 system:role:add 权限。
     *
     * @param dto 角色入参：roleCode 编码（2~50位，唯一）、roleName 名称、
     *            sort 排序（可空默认0）、status 状态（0正常/1停用，可空默认0）、remark 备注
     * @return 统一返回体，data 为新角色 ID；编码已存在时 code=400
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
     * 权限要求：需登录且拥有 system:role:update 权限。角色编码不可修改。
     *
     * @param id  角色 ID
     * @param dto 角色入参（仅名称/排序/状态/备注生效）
     * @return 统一返回体（data 恒为 null）；角色不存在时 code=404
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
     * 删除角色（软删除）
     *
     * 权限要求：需登录且拥有 system:role:delete 权限。软删后角色的权限立即失效（权限聚合过滤已删角色）。
     *
     * @param id 角色 ID
     * @return 统一返回体（data 恒为 null）；角色不存在时 code=404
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

    /**
     * 彻底删除角色（物理删除，无需先软删除）
     *
     * 权限要求：需登录且拥有 system:role:delete 权限。删除前自动清理用户-角色关联；操作不可恢复，前端需弹窗二次确认。
     *
     * @param id 角色 ID
     * @return 统一返回体（data 恒为 null）；角色不存在时 code=404
     * @apiNote DELETE /api/system/role/{id}/hard（需登录且拥有 system:role:delete 权限）
     */
    @SaCheckPermission("system:role:delete")
    @OperationLog(module = "角色管理", action = "彻底删除角色")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.deleteHard(id);
        return Result.success();
    }
}