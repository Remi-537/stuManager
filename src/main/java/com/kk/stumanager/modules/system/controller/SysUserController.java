package com.kk.stumanager.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.vo.SysUserVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;

/** 用户管理 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system")
public class SysUserController {

    private final SysUserService sysUserService;
    private final StuStudentService stuStudentService;

    public SysUserController(SysUserService sysUserService, StuStudentService stuStudentService) {
        this.sysUserService = sysUserService;
        this.stuStudentService = stuStudentService;
    }

    // 权限：需登录且拥有 system:user:add 权限。
    /**
     * 新增用户
     *
     * 管理员建号，可指定身份、归属学院与初始角色。stuwork_manager_test
     *
     * @param dto 新增入参 `SysUserCreate`（JSON 请求体，必填）：username 登录账号（必填，3~50 位且唯一）、
     *            password 初始密码（必填，6~100 位，BCrypt 加密入库）、realName 真实姓名（可空，最长 50 字符）、
     *            userType 用户身份（可空，1教师/2学生，不传默认 1）、userNo 学号/工号（学生时必填）、
     *            collegeId 归属学院 ID（可空，教师数据范围依据；学生按班级所属学院自动覆盖）、
     *            classId 学生班级 ID（仅学生生效，可空=未分班）、phone 联系电话（可空，最长 20 字符）、
     *            email 邮箱（可空，最长 100 字符且需符合邮箱格式）、roleIds 初始角色 ID 数组（可空，传了则覆盖式绑定）、
     *            status 账号状态（可空，0正常/1停用，不传默认 0）
     * @return 统一返回体；成功时 code=200 且 data 为新用户 ID（Long）；
     *         学生身份会同时创建学生档案并自动分配「学生」角色；
     *         登录账号/学号已存在（含已有学生档案）时 code=400，msg 会说明占用者
     */
    @SaCheckPermission("system:user:add")
    @OperationLog(module = "系统管理", action = "新增用户")
    @PostMapping("/user")
    public Result<Long> create(@RequestBody @Valid SysUserCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增用户 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getUsername(), IPUtils.getClientIp(request));
        // 学生账号必须同时建档案：只写 sys_user 会导致"用户管理有、学生管理看不到"
        if (Integer.valueOf(2).equals(dto.getUserType())) {
            return Result.success(stuStudentService.createStudentAccount(dto));
        }
        return Result.success(sysUserService.create(dto));
    }

    // 权限：需登录且拥有 system:user:list 权限。
    /**
     * 分页查询用户列表
     *
     * @param query 查询条件（全部以 query string 传入，均可空）：keyword 登录账号/姓名模糊关键字、
     *              userType 用户身份（1教师/2学生）、status 状态（0正常/1停用）、
     *              deleted 删除标记（0正常/1已删除，回收站视图传 1）、pageNum 页码（从 1 开始）、pageSize 每页条数
     * @return 统一返回体；成功时 code=200 且 data 为分页结果：total=总条数，records=当前页用户列表
     *         （`SysUserVO`，不含密码，含 roles 角色编码）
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

    // 权限：需登录且拥有 system:user:list 权限。
    /**
     * 按 ID 查询用户详情
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 为 `SysUserVO`（不含密码，含 roles 角色编码）；用户不存在时 code=404
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/user/{id}")
    public Result<SysUserVO> getById(@PathVariable @Min(value = 1, message = "用户ID必须为正数") Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询用户详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        SysUserVO vo = SysUserVO.from(sysUserService.findById(id));
        vo.setRoles(sysUserService.findRoleCodes(id));
        return Result.success(vo);
    }

    // 整改 H-20：出参按当前登录者的数据范围收口（admin 全量 / dean·书记本院 / 辅导员本班学生（查教师为本院）/ 学生仅本人），
    // 绝不返回全校账号——旧实现直接把 page() 结果透出，任意登录用户可枚举全校 PII。
    // 权限：仅需登录。**不要用 system:user:list 替代**——业务角色没有该菜单权限。
    /**
     * 查询用户下拉选项
     *
     * 登录即可访问；供党团等业务页选择教师/学生账号，出参按当前登录者的数据范围自动收口。
     *
     * @param userType 用户身份过滤（query 参数，可空，1教师/2学生，不传默认 1）
     * @return 统一返回体；成功时 code=200 且 data 为用户列表（`SysUserVO`，最多 100 条，不含密码、不填充 roles）；
     *         范围收口：admin 全量 / dean·书记本院 / 辅导员本班学生（查教师为本院）/ 学生仅本人
     */
    @SaCheckLogin
    @GetMapping("/user/options")
    public Result<List<SysUserVO>> userOptions(@RequestParam(required = false) Integer userType,
                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[用户下拉选项 userType={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), userType, IPUtils.getClientIp(request));
        return Result.success(sysUserService.optionsInScope(null, userType).stream()
                .map(SysUserVO::from)
                .toList());
    }

    // 权限：需登录且拥有 system:user:update 权限。登录账号可修改（全局唯一）；密码走独立重置流程（重置后强制本人改密）。
    /**
     * 编辑用户
     *
     * @param id  用户 ID（路径参数，必填，必须为正数）
     * @param dto 编辑入参 `SysUserUpdate`（JSON 请求体，字段均可空，仅更新非 null 字段）：username 登录账号（可修改，
     *            3~50 字符且全局唯一，重复时 code=400）、realName 真实姓名（最长 50 字符）、
     *            userType 用户身份（1教师/2学生）、userNo 学号/工号（最长 50 字符）、
     *            collegeId 所属学院 ID（正数）、phone 联系电话（最长 20 字符）、
     *            email 邮箱（最长 100 字符且需符合邮箱格式）、status 状态（0正常/1停用）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404
     */
    @SaCheckPermission("system:user:update")
    @OperationLog(module = "用户管理", action = "编辑用户")
    @PutMapping("/user/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id, @RequestBody @Valid SysUserUpdate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑用户 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 system:user:delete 权限。不能删除当前登录用户。
    /**
     * 逻辑删除用户
     *
     * 删除后进回收站，数据保留可恢复。
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404，删除对象为当前登录用户时 code=400
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "删除用户")
    @DeleteMapping("/user/{id}")
    public Result<Void> deleteSoft(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        checkNotSelf(id);
        log.info("用户[{}] 请求[逻辑删除用户 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.deleteSoft(id);
        return Result.success();
    }

    // 权限：需登录且拥有 system:user:delete 权限。操作不可恢复，前端需弹窗二次确认。
    /**
     * 彻底删除用户
     *
     * 物理删除，无需先逻辑删除。
     *
     * @param id 用户 ID（路径参数，必填，必须为正数）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（同时清理用户-角色关联）；用户不存在时 code=404，删除对象为当前登录用户时 code=400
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

    // 权限：需登录且拥有 system:user:delete 权限。ID 列表包含当前登录用户时整体拒绝。
    /**
     * 批量逻辑删除
     *
     * @param ids 用户 ID 列表（JSON 请求体数组，必填且不能为空）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；数组为空时 code=400，ID 列表包含当前登录用户时 code=400
     */
    @SaCheckPermission("system:user:delete")
    @OperationLog(module = "用户管理", action = "批量删除用户")
    @DeleteMapping("/user/batch")
    public Result<Void> deleteSoftBatch(@RequestBody List<Long> ids, HttpServletRequest request) {
        checkNotSelfAny(ids);
        log.info("用户[{}] 请求[批量逻辑删除 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), ids, IPUtils.getClientIp(request));
        sysUserService.deleteSoft(ids);
        return Result.success();
    }

    // 权限：需登录且拥有 system:user:delete 权限。操作不可恢复，前端需弹窗二次确认。
    /**
     * 批量彻底删除用户
     *
     * 物理删除，无需先逻辑删除。
     *
     * @param ids 用户 ID 列表（JSON 请求体数组，必填且不能为空）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（同时清理用户-角色关联）；数组为空时 code=400，ID 列表包含当前登录用户时 code=400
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

    // 权限：需登录且拥有 system:user:assign 权限。覆盖式：先清空旧角色再写入新角色。
    /**
     * 为用户分配角色
     *
     * @param id      用户 ID（路径参数，必填，必须为正数）
     * @param roleIds 角色 ID 列表（JSON 请求体数组，必填且不能为空，覆盖式写入）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；用户不存在时 code=404，角色列表为空时 code=400
     */
    @SaCheckPermission("system:user:assign")
    @OperationLog(module = "用户管理", action = "分配角色")
    @PostMapping("/user/{id}/roles")
    public Result<Void> assignRoles(@PathVariable @Min(1) Long id, @RequestBody List<Long> roleIds, HttpServletRequest request) {
        log.info("用户[{}] 请求[为用户 id={} 分配角色 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, roleIds, IPUtils.getClientIp(request));
        sysUserService.assignRoles(id, roleIds);
        return Result.success();
    }


    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 用户管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @param keyword 登录账号、姓名或学号/工号关键字，可空
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/user/recycle/page")
    public Result<PageResult<SysUser>> recyclePage(@RequestParam(required = false) Integer pageNum,
                                                       @RequestParam(required = false) Integer pageSize,
                                                       @RequestParam(required = false) String keyword,
                                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[用户管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysUserService.recyclePage(pageNum == null ? 1 : pageNum,
                pageSize == null ? 10 : pageSize, keyword));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 用户管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "用户管理", action = "回收站恢复")
    @PutMapping("/user/recycle/{id}/restore")
    public Result<Void> restore(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[用户管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysUserService.restore(id);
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
