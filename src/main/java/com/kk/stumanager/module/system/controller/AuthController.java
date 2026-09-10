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
 * 注册、登录、注销、获取当前登录用户信息。
 */
@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;

    public AuthController(SysUserService sysUserService, SysMenuService sysMenuService) {
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
    }

    /**
     * 注册用户（自助注册）
     *
     * 权限要求：公开接口，无需登录。注册成功即创建学生身份账号（userType=2）。
     *
     * @param dto 注册入参 {@code SysUserRegister}（JSON 请求体，必填）：username 登录账号（必填，3~50 位，需全局唯一）、
     *            password 登录密码（必填，6~100 位，入库前 BCrypt 加密）、realName 真实姓名（可空，最长 50 字符）、
     *            phone 联系电话（可空，最长 20 字符）、email 邮箱（可空，最长 100 字符且需符合邮箱格式）
     * @return 统一返回体；成功时 code=200 且 data 为新用户 ID（Long）；登录账号已存在时 code=400
     * @apiNote POST /auth/register
     */
    @OperationLog(module = "认证", action = "注册用户")
    @PostMapping("/register")
    public Result<Long> register(@RequestBody @Valid SysUserRegister dto, HttpServletRequest request) {
        log.info("注册新用户: {}", dto.getUsername());
        return Result.success(sysUserService.register(dto));
    }

    /**
     * 用户登录
     *
     * 权限要求：公开接口。登录态写入 Cookie（apptoken），响应体不返回 token。
     *
     * @param dto 登录入参 {@code SysUserLogin}（JSON 请求体，必填）：username 登录账号（必填）、password 登录密码（必填）
     * @return 统一返回体；成功时 code=200 且 data 为当前用户信息（id/username/realName/userType/userNo/phone/email/status/roles/perms，不含密码）；
     *         用户名或密码错误时 code=401，账号已停用时 code=403
     * @apiNote POST /auth/login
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
     * 退出登录
     *
     * 权限要求：需登录。
     *
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（服务端登录态已清除，Cookie 由前端清理）
     * @apiNote POST /auth/logout（需登录）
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
     * 查询当前登录用户信息
     *
     * 权限要求：需登录。
     *
     * @return 统一返回体；成功时 code=200 且 data 为当前用户信息（id/username/realName/userType/userNo/phone/email/status/deleted/createTime，含 roles 角色编码与 perms 权限标识，不含密码）；
     *         未登录或登录已过期时 code=401
     * @apiNote GET /auth/me（需登录）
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