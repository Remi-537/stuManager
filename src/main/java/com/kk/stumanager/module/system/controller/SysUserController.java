package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysUserCreate;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ModelAttribute;   // GET 查询对象标注：文档工具按字段展开为 query 参数（Boot4 已移除 @ParameterObject）

import java.util.List;

/**
 * 系统维护/用户管理
 *
 * @module 学工管理系统
 *
 * 用户分页查询、详情、编辑、分配角色、软删/硬删（含批量）、回收站视图。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system")
public class SysUserController {

    private final SysUserService sysUserService;

    public SysUserController(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    /**
     * 新增用户（管理员建号）
     *
     * 权限要求：需登录且拥有 system:user:add 权限。
     *
     * @param dto 新增入参 {@code SysUserCreate}（JSON 请求体，必填）：username 登录账号（必填，3~50 位且唯一）、
     *            password 初始密码（必填，6~100 位，BCrypt 加密入库）、realName 真实姓名（可空，最长 50 字符）、
     *            userType 用户身份（可空，1教师/2学生，不传默认 1）、userNo 学号/工号（可空，最长 50 字符）、
     *            collegeId 归属学院 ID（可空，教师数据范围依据）、phone 联系电话（可空，最长 20 字符）、
     *            email 邮箱（可空，最长 100 字符且需符合邮箱格式）、roleIds 初始角色 ID 数组（可空，传了则覆盖式绑定）、
     *            status 账号状态（可空，0正常/1停用，不传默认 0）
     * @return 统一返回体；成功时 code=200 且 data 为新用户 ID（Long）；登录账号已存在时 code=400
     * @apiNote POST /system/user（需登录且拥有 system:user:add 权限）
     */
    @SaCheckPermission("system:user:add")
    @OperationLog(module = "系统管理", action = "新增用户")
    @PostMapping("/user")
    public Result<Long> create(@RequestBody @Valid SysUserCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增用户 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getUsername(), IPUtils.getClientIp(request));
        return Result.success(sysUserService.create(dto));
    }

    /**
     * 分页查询用户列表
     *
     * 权限要求：需登录且拥有 system:user:list 权限。
     *
     * @param query 查询条件（全部以 query string 传入，均可空）：keyword 登录账号/姓名模糊关键字、
     *              userType 用户身份（1教师/2学生）、status 状态（0正常/1停用）、
     *              deleted 删除标记（0正常/1已删除，回收站视图传 1）、pageNum 页码（从 1 开始）、pageSize 每页条数
     * @return 统一返回体；成功时 code=200 且 data 为分页结果：total=总条数，records=当前页用户列表
     *         （{@code SysUserVO}，不含密码，含 roles 角色编码）
     * @apiNote GET /system/user/list?pageNum=1&pageSize=10&keyword=张&userType=2（需登录且拥有 system:user:list 权限）
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/user/list")
    public Result<PageResult<SysUserVO>> list(@ModelAttribute SysUserQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询用户列表 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysUser> page = sysUserService.page(query);
        List<SysUserVO> records = page.getRecords().stream().map(user -> {
            SysUserVO vo = SysUserVO.from(user);
            vo.setRoles(sysUserService.findRoleCodes(user.getId()));
            return vo;
        }).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询用户详情
     *
     * 权限要求：需登录且拥有 system:user:list 权限。
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 为 {@code SysUserVO}（不含密码，含 roles 角色编码）；用户不存在时 code=404
     * @apiNote GET /system/user/{id}（需登录且拥有 system:user:list 权限）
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
     * 查询用户下拉选项（登录即可；供党团等业务页选择教师/学生账号）
     *
     * 权限要求：仅需登录。**不要用 system:user:list 替代**——业务角色没有该菜单权限。
     *
     * @param userType 用户身份过滤（query 参数，可空，1教师/2学生，不传默认 1）
     * @return 统一返回体；成功时 code=200 且 data 为用户列表（{@code SysUserVO}，最多 100 条——传 500 被 Service 分页上限收敛，不含密码、不填充 roles）
     * @apiNote GET /system/user/options?userType=1（需登录）
     */
    @SaCheckLogin
    @GetMapping("/user/options")
    public Result<List<SysUserVO>> userOptions(@RequestParam(required = false) Integer userType,
                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[用户下拉选项 userType={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), userType, IPUtils.getClientIp(request));
        SysUserQuery query = new SysUserQuery();
        query.setPageNum(1);
        query.setPageSize(500);
        query.setUserType(userType == null ? 1 : userType);
        PageResult<SysUser> page = sysUserService.page(query);
        return Result.success(page.getRecords().stream().map(SysUserVO::from).toList());
    }

    /**
     * 编辑用户
     *
     * 权限要求：需登录且拥有 system:user:update 权限。登录账号与密码不可修改。
     *
     * @param id  用户 ID（路径参数，必填，必须为正数）
     * @param dto 编辑入参 {@code SysUserUpdate}（JSON 请求体，字段均可空，仅更新非 null 字段）：realName 真实姓名（最长 50 字符）、
     *            userType 用户身份（1教师/2学生）、userNo 学号/工号（最长 50 字符）、
     *            collegeId 所属学院 ID（正数）、phone 联系电话（最长 20 字符）、
     *            email 邮箱（最长 100 字符且需符合邮箱格式）、status 状态（0正常/1停用）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404
     * @apiNote PUT /system/user/{id}（需登录且拥有 system:user:update 权限）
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
     * 软删除用户（进回收站）
     *
     * 权限要求：需登录且拥有 system:user:delete 权限。不能删除当前登录用户。
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404，删除对象为当前登录用户时 code=400
     * @apiNote DELETE /system/user/{id}（需登录且拥有 system:user:delete 权限）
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
     * 彻底删除用户（物理删除，无需先软删除）
     *
     * 权限要求：需登录且拥有 system:user:delete 权限。操作不可恢复，前端需弹窗二次确认。
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（同时清理用户-角色关联）；用户不存在时 code=404，删除对象为当前登录用户时 code=400
     * @apiNote DELETE /system/user/{id}/hard（需登录且拥有 system:user:delete 权限）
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
     * 权限要求：需登录且拥有 system:user:delete 权限。ID 列表包含当前登录用户时整体拒绝。
     *
     * @param ids 用户 ID 列表（JSON 请求体数组，必填且不能为空）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；数组为空时 code=400，ID 列表包含当前登录用户时 code=400
     * @apiNote DELETE /system/user/batch（body 为 ID 数组，需登录且拥有 system:user:delete 权限）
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
     * 批量彻底删除（物理删除，无需先软删除）
     *
     * 权限要求：需登录且拥有 system:user:delete 权限。操作不可恢复，前端需弹窗二次确认。
     *
     * @param ids 用户 ID 列表（JSON 请求体数组，必填且不能为空）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（同时清理用户-角色关联）；数组为空时 code=400，ID 列表包含当前登录用户时 code=400
     * @apiNote DELETE /system/user/batch-hard（body 为 ID 数组，需登录且拥有 system:user:delete 权限）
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
     * 权限要求：需登录且拥有 system:user:assign 权限。覆盖式：先清空旧角色再写入新角色。
     *
     * @param id      用户 ID（路径参数，必填，必须为正数）
     * @param roleIds 角色 ID 列表（JSON 请求体数组，必填且不能为空，覆盖式写入）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404，角色列表为空时 code=400
     * @apiNote POST /system/user/{id}/roles（需登录且拥有 system:user:assign 权限）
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