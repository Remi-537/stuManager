package com.kk.stumanager.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.security.LoginAttemptGuard;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.system.dto.ChangePassword;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.LoginSecurityService;
import com.kk.stumanager.modules.system.service.SysMenuService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.LoginCredentialVO;
import com.kk.stumanager.modules.system.vo.AuthTokenVO;
import com.kk.stumanager.modules.system.vo.SysUserVO;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 认证 */
@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;
    private final LoginSecurityService loginSecurityService;
    private final FileService fileService;
    private final LoginAttemptGuard loginAttemptGuard;

    public AuthController(SysUserService sysUserService, SysMenuService sysMenuService,
                          LoginSecurityService loginSecurityService, FileService fileService,
                          LoginAttemptGuard loginAttemptGuard) {
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
        this.loginSecurityService = loginSecurityService;
        this.fileService = fileService;
        this.loginAttemptGuard = loginAttemptGuard;
    }

    /**
     * 上传当前用户头像
     *
     * @param file 头像图片文件，必填
     * @return 更新后的当前用户信息
     */
    @SaCheckLogin
    @OperationLog(module = "认证", action = "上传头像")
    @PostMapping("/avatar")
    public Result<SysUserVO> uploadAvatar(@RequestParam("file") MultipartFile file) {
        String contentType = file == null ? null : file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new com.kk.stumanager.common.exception.BusinessException("头像只能上传图片文件");
        }
        FileUploadVO upload = fileService.upload(file);
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserUpdate update = new SysUserUpdate();
        update.setAvatarUrl(upload.getUrl());
        sysUserService.update(userId, update);
        SysUser user = sysUserService.getCurrentUser();
        SysUserVO vo = SysUserVO.from(user);
        vo.setRoles(sysUserService.findRoleCodes(user.getId()));
        vo.setPerms(sysMenuService.findPermsByUserId(user.getId()));
        return Result.success(vo);
    }

    // 权限：公开接口，无需登录。注册成功即创建学生身份账号（userType=2）。
    /**
     * 注册用户
     *
     * 自助注册，账号密码由用户自行填写。
     *
     * @param dto 注册入参 `SysUserRegister`（JSON 请求体，必填）：username 登录账号（必填，3~50 位，需全局唯一）、
     *            password 登录密码（必填，6~100 位，入库前 BCrypt 加密）、realName 真实姓名（可空，最长 50 字符）、
     *            phone 联系电话（可空，最长 20 字符）、email 邮箱（可空，最长 100 字符且需符合邮箱格式）
     * @return 统一返回体；成功时 code=200 且 data 为新用户 ID（Long）；登录账号已存在时 code=400
     */
    @OperationLog(module = "认证", action = "注册用户")
    @PostMapping("/register")
    public Result<Long> register(@RequestBody @Valid SysUserRegister dto, HttpServletRequest request) {
        log.info("注册新用户: {}", dto.getUsername());
        return Result.success(sysUserService.register(dto));
    }

    // 权限：公开接口（不含任何用户数据，只有公钥与随机串）。每次登录前先调它取加密材料。
    /**
     * 获取登录加密凭证
     *
     * 返回 RSA 公钥与一次性 nonce：前端用公钥加密密码、随 nonce 一起提交登录，
     * 使明文密码不出现在网络请求、访问日志与网关日志中。nonce 一次一用、默认 60 秒过期；
     * 开启 Redis 时存入共享存储，多实例部署下取凭证与登录可落到不同节点。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体）。
     *
     * @return 统一返回体，data 为 `LoginCredentialVO`（keyId/algorithm/publicKey/nonce/expireSeconds）；
     *         加密开关关闭时 algorithm 为 PLAINTEXT 且 publicKey 与 nonce 均为 null
     */
    @GetMapping("/login/credential")
    public Result<LoginCredentialVO> loginCredential() {
        return Result.success(loginSecurityService.issueCredential());
    }

    // 权限：公开接口。登录态写入 Cookie（apptoken），响应体不返回 token。
    /**
     * 用户登录
     *
     * @param dto 登录入参 `SysUserLogin`（JSON 请求体，必填）：username 登录账号（必填，支持用户名或学号/工号）、
     *            password 登录密码（必填，须为 RSA-OAEP 密文即 Base64 串）、
     *            keyId 密钥标识（必填，取自「获取登录加密凭证」）、nonce 一次性登录凭证（必填，同上）
     * @return 统一返回体；成功时 code=200 且 data 为当前用户信息（id/username/realName/userType/userNo/phone/email/status/mustChangePassword/roles/perms，不含密码）；
     *         mustChangePassword=1 表示首次登录或管理员重置密码后必须改密，前端应跳转改密页；
     *         账号或密码错误时 code=401，账号已停用时 code=403，
     *         凭证缺失/过期/已使用或密文解不开时 code=1001（前端会重新取凭证自动重试一次）；
     *         同一账号 15 分钟内失败 5 次或同一 IP 失败 30 次后锁定 15 分钟，期间登录返回 code=429
     */
    @OperationLog(module = "认证", action = "用户登录")
    @PostMapping("/login")
    public Result<SysUserVO> login(@RequestBody @Valid SysUserLogin dto, HttpServletRequest request) {
        String ip = IPUtils.getClientIp(request);
        // 先查锁定再解密：锁定期内直接 429，既不消耗 nonce，也不做无意义的 RSA/BCrypt 运算
        loginAttemptGuard.assertAllowed(dto.getUsername(), ip);
        log.info("{} 请求登录，IP地址为 {}", dto.getUsername(), ip);
        // 传输层解密：把「密文密码」就地换成明文（就地替换是为了让操作日志切面
        // 仍按 password 字段名命中它的脱敏规则，绝不会把明文写进 sys_oper_log）
        dto.setPassword(loginSecurityService.resolvePlainPassword(dto));
        // 整改 C-01：login() 内部已按「用户名 或 学号/工号」双通道认证并返回实体；
        // 旧实现此处又按 username 回查，用学号/工号登录时必然拿到 null → NPE → 500（且会话已建立）。
        SysUser user = authenticateTracked(dto, ip);
        SysUserVO userVO = SysUserVO.from(user);
        userVO.setRoles(sysUserService.findRoleCodes(user.getId()));
        userVO.setPerms(sysMenuService.findPermsByUserId(user.getId()));
        return Result.success(userVO);
    }

    // 权限：公开接口。与 /auth/login 同一套账号校验，差别只在
    //   ① 密码按**明文**提交（仅小程序等无法做 RSA 加密的客户端，必须走 HTTPS）；
    //   ② 响应体显式返回 token，供客户端后续以 `satoken` 请求头携带。
    /**
     * 登录并返回 token（小程序专用）
     *
     * @param dto 登录入参（JSON 请求体）：username 登录账号（支持用户名或学号/工号）、password 明文密码
     * @return 统一返回体，data 为 `{token, user}`；账号或密码错误 code=401，账号停用 code=403，
     *         失败锁定规则与 /auth/login 一致，锁定期内 code=429
     */
    @OperationLog(module = "认证", action = "小程序登录")
    @PostMapping("/login-token")
    public Result<AuthTokenVO> loginToken(@RequestBody @Valid SysUserLogin dto, HttpServletRequest request) {
        String ip = IPUtils.getClientIp(request);
        loginAttemptGuard.assertAllowed(dto.getUsername(), ip);
        log.info("{} 请求小程序登录，IP地址为 {}", dto.getUsername(), ip);
        // 不走 RSA 解密：小程序侧明文提交，由 HTTPS 保证传输安全（Web 端仍强制密文）
        SysUser user = authenticateTracked(dto, ip);
        SysUserVO userVO = SysUserVO.from(user);
        userVO.setRoles(sysUserService.findRoleCodes(user.getId()));
        userVO.setPerms(sysMenuService.findPermsByUserId(user.getId()));
        AuthTokenVO vo = new AuthTokenVO();
        vo.setToken(StpUtil.getTokenValue());
        vo.setUser(userVO);
        return Result.success(vo);
    }

    /**
     * 认证并按结果维护失败计数。
     *
     * 只有「账号或密码错误」计入失败次数；停用账号、nonce 失效不计，
     * 避免攻击者用无效 nonce 恶意触发他人账号锁定。
     * 计数写入本身失败时只记日志，不覆盖原始认证结果——可用性让位于明确的业务错误。
     */
    private SysUser authenticateTracked(SysUserLogin dto, String ip) {
        try {
            SysUser user = sysUserService.login(dto);
            try {
                loginAttemptGuard.recordSuccess(dto.getUsername(), ip);
            } catch (BusinessException e) {
                log.warn("清除登录失败计数失败: {}", e.getMessage());
            }
            return user;
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.UNAUTHORIZED) {
                try {
                    loginAttemptGuard.recordFailure(dto.getUsername(), ip);
                } catch (BusinessException guardError) {
                    log.warn("记录登录失败次数失败: {}", guardError.getMessage());
                }
            }
            throw e;
        }
    }

    // 权限：需登录。
    /**
     * 退出登录
     *
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（服务端登录态已清除，Cookie 由前端清理）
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

    // 权限：需登录。首次登录 / 管理员重置密码后，其它接口会被强制改密拦截，仅本接口等少数入口放行。
    /**
     * 修改本人密码
     *
     * 校验原密码、拒绝新旧密码相同；成功后清除 mustChangePassword 并注销该用户全部会话，需用新密码重新登录。
     *
     * @param dto 改密入参 `ChangePassword`（JSON 请求体，必填）：oldPassword 原密码、newPassword 新密码（8~100 位）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；原密码错误或新旧密码相同时 code=400
     */
    @SaCheckLogin
    @OperationLog(module = "认证", action = "修改密码")
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestBody @Valid ChangePassword dto, HttpServletRequest request) {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("用户[{}] 请求[修改密码], IP地址为 {}", userId, IPUtils.getClientIp(request));
        sysUserService.changePassword(userId, dto);
        return Result.success();
    }

    // 权限：需登录。
    /**
     * 查询当前登录用户信息
     *
     * @return 统一返回体；成功时 code=200 且 data 为当前用户信息（id/username/realName/userType/userNo/phone/email/status/mustChangePassword/deleted/createTime，含 roles 角色编码与 perms 权限标识，不含密码）；
     *         未登录或登录已过期时 code=401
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
