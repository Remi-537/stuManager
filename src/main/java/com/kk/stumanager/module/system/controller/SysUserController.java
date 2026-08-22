package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysUserQuery;
import com.kk.stumanager.module.system.dto.SysUserUpdate;
import com.kk.stumanager.module.system.entity.SysUser;
import com.kk.stumanager.module.system.service.SysUserService;
import com.kk.stumanager.module.system.vo.SysUserVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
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
 * 用户管理接口
 *
 * <p>提供分页查询、详情、编辑、分配角色、软删除/批量删除、彻底删除等接口（需拥有对应权限）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/demo")
public class SysUserController {

    private final SysUserService sysUserService;

    public SysUserController(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    /**
     * 分页查询用户列表
     *
     * @param query 查询条件：keyword、userType、status、deleted、pageNum、pageSize
     * @return 统一返回体，data 为分页结果（total + records）
     * @apiNote GET /api/demo/user/list?pageNum=1&pageSize=10&keyword=张&userType=2（需拥有 system:user:list 权限）
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/user/list")
    public Result<PageResult<SysUserVO>> list(SysUserQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询用户列表 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysUser> page = sysUserService.page(query);
        // 分页数据转 VO 并补充角色（N+1：每页最多 pageSize 次角色查询，可接受）
        List<SysUserVO> records = page.getRecords().stream().map(user -> {
            SysUserVO vo = SysUserVO.from(user);
            vo.setRoles(sysUserService.findRoleCodes(user.getId()));
            return vo;
        }).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询用户
     *
     * @param id 用户 ID（路径参数，必须为正数）
     * @return 统一返回体，data 为用户对象（不含密码字段）；用户不存在时 code=404
     * @apiNote GET /api/demo/user/{id}（需拥有 system:user:list 权限）
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/user/{id}")
    public Result<SysUserVO> getById(@PathVariable @Min(value = 1, message = "用户ID必须为正数") Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询用户详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        SysUserVO vo = SysUserVO.from(sysUserService.findById(id));
        vo.setRoles(sysUserService.findRoleCodes(id));
        return Result.success(vo);
    }

    /**
     * 编辑用户（管理员）
     *
     * @param id  用户 ID
     * @param dto 可编辑字段：姓名/身份/业务编号/电话/邮箱/状态
     * @return 统一返回体
     * @apiNote PUT /api/demo/user/{id}（需拥有 system:user:update 权限）
     */
    @SaCheckPermission("system:user:update")
    @OperationLog(module = "用户管理", action = "编辑用户")
    @PutMapping("/user/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id, @RequestBody @Valid SysUserUpdate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑用户 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.update(id, dto);
        return Result.success();
    }

    /**
     * 软删除用户（回收站）
     *
     * @param id 用户 ID
     * @return 统一返回体
     * @apiNote DELETE /api/demo/user/{id}（需拥有 system:user:delete 权限）
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "删除用户")
    @DeleteMapping("/user/{id}")
    public Result<Void> deleteSoft(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        checkNotSelf(id);
        log.info("用户[{}] 请求[软删除用户 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.deleteSoft(id);
        return Result.success();
    }

    /**
     * 彻底删除用户（仅限已软删用户）
     *
     * @param id 用户 ID
     * @return 统一返回体
     * @apiNote DELETE /api/demo/user/{id}/hard（需拥有 system:user:delete 权限）
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "彻底删除用户")
    @DeleteMapping("/user/{id}/hard")
    public Result<Void> deleteHard(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        checkNotSelf(id);
        log.info("用户[{}] 请求[彻底删除用户 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.deleteHard(id);
        return Result.success();
    }

    /**
     * 批量软删除
     *
     * @param ids 用户 ID 列表
     * @return 统一返回体
     * @apiNote DELETE /api/demo/user/batch（body 为 ID 数组，需拥有 system:user:delete 权限）
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "批量删除用户")
    @DeleteMapping("/user/batch")
    public Result<Void> deleteSoftBatch(@RequestBody List<Long> ids, HttpServletRequest request) {
        checkNotSelfAny(ids);
        log.info("用户[{}] 请求[批量软删除 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), ids, IPUtils.getClientIp(request));
        sysUserService.deleteSoft(ids);
        return Result.success();
    }

    /**
     * 批量彻底删除（仅限已软删用户）
     *
     * @param ids 用户 ID 列表
     * @return 统一返回体
     * @apiNote DELETE /api/demo/user/batch-hard（body 为 ID 数组，需拥有 system:user:delete 权限）
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "批量彻底删除用户")
    @DeleteMapping("/user/batch-hard")
    public Result<Void> deleteHardBatch(@RequestBody List<Long> ids, HttpServletRequest request) {
        checkNotSelfAny(ids);
        log.info("用户[{}] 请求[批量彻底删除 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), ids, IPUtils.getClientIp(request));
        sysUserService.deleteHard(ids);
        return Result.success();
    }

    /**
     * 为用户分配角色（覆盖式）
     *
     * @param id      用户 ID
     * @param roleIds 角色 ID 列表（JSON 数组）
     * @return 统一返回体
     * @apiNote POST /api/demo/user/{id}/roles（需拥有 system:user:assign 权限）
     */
    @SaCheckPermission("system:user:assign")
    @OperationLog(module = "用户管理", action = "分配角色")
    @PostMapping("/user/{id}/roles")
    public Result<Void> assignRoles(@PathVariable @Min(1) Long id, @RequestBody List<Long> roleIds, HttpServletRequest request) {
        log.info("用户[{}] 请求[为用户 id={} 分配角色 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, roleIds, IPUtils.getClientIp(request));
        sysUserService.assignRoles(id, roleIds);
        return Result.success();
    }

    /** 安全阀：不允许删除当前登录用户自己 */
    private void checkNotSelf(Long id) {
        if (StpUtil.getLoginIdAsLong() == id) {
            throw new BusinessException("不能删除当前登录用户");
        }
    }

    /** 安全阀：批量删除的 ID 列表包含自己时整体拒绝 */
    private void checkNotSelfAny(List<Long> ids) {
        if (ids != null && ids.contains(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException("不能删除当前登录用户");
        }
    }
}
