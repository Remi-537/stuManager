package com.kk.stumanager.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.vo.SysRoleVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.entity.SysRole;
import org.springframework.web.bind.annotation.RequestParam;

/** 角色管理 */
@Slf4j
@RestController
@RequestMapping("/system/role")
public class SysRoleController {

    private final SysRoleService sysRoleService;

    public SysRoleController(SysRoleService sysRoleService) {
        this.sysRoleService = sysRoleService;
    }

    // 权限：需登录且拥有 system:role:list 权限。
    /**
     * 查询所有角色
     *
     * @return 统一返回体；成功时 code=200 且 data 为角色列表（`SysRoleVO`：id/roleCode/roleName/sort/status/remark/createTime，按 sort 升序，不含已软删角色）
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/list")
    public Result<List<SysRoleVO>> list(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色列表], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysRoleService.findAll().stream().map(SysRoleVO::from).toList());
    }

    // 权限：需登录且拥有 system:role:list 权限。
    /**
     * 按 ID 查询角色
     *
     * @param id 角色 ID（路径参数，必填）
     * @return 统一返回体；成功时 code=200 且 data 为 `SysRoleVO`（id/roleCode/roleName/sort/status/remark/createTime）；角色不存在或已软删时 code=404
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/{id}")
    public Result<SysRoleVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询角色详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysRoleVO.from(sysRoleService.findById(id)));
    }

    // 权限：需登录且拥有 system:role:add 权限；若携带 menuIds（附带授权），额外要求 system:role:assign 权限。
    /**
     * 新增角色
     *
     * @param dto 角色入参 `SysRoleCreate`（JSON 请求体，必填）：roleCode 角色编码（必填，2~50 位且唯一）、
     *            roleName 角色名称（必填）、sort 显示排序（可空，默认 0）、status 状态（可空，0正常/1停用，默认 0）、
     *            remark 备注（可空）、menuIds 菜单 ID 集合（可空，非空时同步为该角色授权，与角色同事务落库）
     * @return 统一返回体；成功时 code=200 且 data 为新角色 ID（Long）；角色编码已存在时 code=400
     */
    @SaCheckPermission("system:role:add")
    @OperationLog(module = "角色管理", action = "新增角色")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysRoleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增角色 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getRoleCode(), IPUtils.getClientIp(request));
        // 带了 menuIds 就等于顺带做了一次角色授权，而授权口（PUT /system/menu/role-menu/{id}）要求
        // system:role:assign——这里补同样的关卡，否则只有 role:add 的人也能给自己造个"超管角色"
        if (dto.getMenuIds() != null && !dto.getMenuIds().isEmpty()) {
            StpUtil.checkPermission("system:role:assign");
        }
        return Result.success(sysRoleService.create(dto));
    }

    // 权限：需登录且拥有 system:role:update 权限（角色编码不可修改）；若携带 menuIds（附带授权），额外要求 system:role:assign 权限。
    /**
     * 修改角色
     *
     * @param id  角色 ID（路径参数，必填）
     * @param dto 角色入参 `SysRoleCreate`（JSON 请求体）：roleCode 角色编码（校验必填但服务端不参与修改，传原值即可）、
     *            roleName 角色名称（必填）、sort 显示排序（可空，默认 0）、status 状态（可空，0正常/1停用，默认 0）、
     *            remark 备注（可空）、menuIds 菜单 ID 集合（可空，非空时覆盖式更新该角色权限；为空则保持原有关联不变）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；角色不存在或已软删时 code=404
     */
    @SaCheckPermission("system:role:update")
    @OperationLog(module = "角色管理", action = "修改角色")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SysRoleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // 同 create：带 menuIds 就是授权动作，必须持有 system:role:assign（口径与专用授权接口一致）
        if (dto.getMenuIds() != null && !dto.getMenuIds().isEmpty()) {
            StpUtil.checkPermission("system:role:assign");
        }
        sysRoleService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 system:role:delete 权限。软删后角色的权限立即失效（权限聚合过滤已删角色）。
    /**
     * 删除角色
     *
     * 逻辑删除，角色数据保留可恢复。
     *
     * @param id 角色 ID（路径参数，必填）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（关联的用户-角色数据保留，可恢复）；角色不存在或已软删时 code=404
     */
    @SaCheckPermission("system:role:delete")
    @OperationLog(module = "角色管理", action = "删除角色")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 system:role:delete 权限。删除前自动清理用户-角色关联；操作不可恢复，前端需弹窗二次确认。
    /**
     * 彻底删除角色
     *
     * 物理删除，无需先逻辑删除。
     *
     * @param id 角色 ID（路径参数，必填，无论是否已软删都可彻底删除）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（同时清理用户-角色、角色-菜单关联）；角色不存在时 code=404
     */
    @SaCheckPermission("system:role:delete")
    @OperationLog(module = "角色管理", action = "彻底删除角色")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除角色 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.deleteHard(id);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 角色管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<SysRole>> recyclePage(@RequestParam(required = false) Integer pageNum,
                                                       @RequestParam(required = false) Integer pageSize,
                                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[角色管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysRoleService.recyclePage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 角色管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "角色管理", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restore(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[角色管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysRoleService.restore(id);
        return Result.success();
    }

}