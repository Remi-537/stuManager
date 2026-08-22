package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysUserLogin;
import com.kk.stumanager.module.system.dto.SysUserRegister;
import com.kk.stumanager.module.system.entity.SysUser;
import com.kk.stumanager.module.system.service.SysMenuService;
import com.kk.stumanager.module.system.service.SysUserService;
import com.kk.stumanager.module.system.vo.SysUserVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统维护/认证
 *
 * @module 学工管理系统
 *
 * <p>注册、登录、注销、获取当前登录用户信息。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;

    public AuthController(SysUserService sysUserService, SysMenuService sysMenuService) {
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
    }

    /**
     * 注册
     *
     * <p>权限要求：公开接口，无需登录。注册成功即创建学生身份账号（userType=2）。</p>
     *
     * @param dto 注册入参：username 登录账号（3~50位）、password 密码（6~100位）、
     *            realName 姓名（可选）、phone 电话（可选）、email 邮箱（可选）
     * @return 统一返回体，data 为新用户 ID；账号已存在时 code=400
     * @apiNote POST /api/auth/register
     */
    @OperationLog(module = "认证", action = "注册用户")
    @PostMapping("/register")
    public Result<Long> register(@RequestBody @Valid SysUserRegister dto, HttpServletRequest request) {
        log.info("注册新用户: {}", dto.getUsername());
        return Result.success(sysUserService.register(dto));
    }

    /**
     * 登录
     *
     * <p>权限要求：公开接口。登录态写入 Cookie（apptoken），响应体不返回 token。</p>
     *
     * @param dto 登录入参：username 登录账号、password 密码
     * @return 统一返回体，data 为当前用户信息（id/username/realName/userType/userNo/phone/email/status/roles/perms，不含密码）；
     *         账号密码错误时 code=401
     * @apiNote POST /api/auth/login
     */
    @OperationLog(module = "认证", action = "用户登录")
    @PostMapping("/login")
    public Result<SysUserVO> login(@RequestBody @Valid SysUserLogin dto, HttpServletRequest request) {
        String ip = IPUtils.getClientIp(request);
        log.info("{} 请求登录，IP地址为 {}", dto.getUsername(), ip);
        sysUserService.login(dto);
        SysUser user = sysUserService.findByUsername(dto.getUsername());
        SysUserVO userVO = SysUserVO.from(user);
        userVO.setRoles(sysUserService.findRoleCodes(user.getId()));
        userVO.setPerms(sysMenuService.findPermsByUserId(user.getId()));
        return Result.success(userVO);
    }

    /**
     * 注销
     *
     * <p>权限要求：需登录。</p>
     *
     * @return 统一返回体（data 恒为 null）
     * @apiNote POST /api/auth/logout（需登录）
     */
    @SaCheckLogin
    @OperationLog(module = "认证", action = "用户退出")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String ip = IPUtils.getClientIp(request);
        Long userId = StpUtil.getLoginIdAsLong();
        String userName = sysUserService.findById(userId).getUsername();
        log.info("{} 退出登录，IP地址为 {}", userName, ip);
        StpUtil.logout();
        return Result.success();
    }

    /**
     * 获取当前登录用户信息
     *
     * <p>权限要求：需登录。</p>
     *
     * @return 统一返回体，data 为当前用户信息（含角色与权限标识，不含密码）；未登录时 code=401
     * @apiNote GET /api/auth/me（需登录）
     */
    @SaCheckLogin
    @GetMapping("/me")
    public Result<SysUserVO> me(HttpServletRequest request) {
        log.info("用户[{}] 请求[获取当前用户信息], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        SysUser user = sysUserService.getCurrentUser();
        SysUserVO vo = SysUserVO.from(user);
        vo.setRoles(sysUserService.findRoleCodes(user.getId()));
        vo.setPerms(sysMenuService.findPermsByUserId(user.getId()));
        return Result.success(vo);
    }
}
