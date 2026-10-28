package com.kk.stumanager.common.security;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * 用户状态拦截器：拦截"已登录但用户已被软删/停用"的残留会话，并执行首次登录强制改密。
 *
 * 背景：Sa-Token 的登录态存在服务端会话里，与数据库无关——
 * 管理员软删用户后，该用户"软删前已登录"的会话仍然有效，
 * 仅靠 @SaCheckPermission 拦不住 @SaCheckLogin 类端点（如字典下拉）。
 * 本拦截器在每个请求时兜底校验一次：用户已删/停用 → 强制登出并抛 401；
 * 必须改密 → 只放行改密、登出、当前用户信息等少数入口，其余返回 1002。
 */
@Component
public class UserStatusInterceptor implements HandlerInterceptor {

    /** 强制改密期间仍可访问的入口（登录相关路径另行按前缀放行） */
    private static final Set<String> PASSWORD_CHANGE_WHITELIST =
            Set.of("/auth/change-password", "/auth/logout", "/auth/me", "/error");

    private final SysUserMapper sysUserMapper;

    public UserStatusInterceptor(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // ① 未登录的请求不用管（交给 SaInterceptor/注解去拦）
        if (!StpUtil.isLogin()) {
            return true;
        }
        // ② 已登录：取登录 ID 查用户"活着"状态
        Long userId;
        try {
            userId = StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return true;   // 取不到 ID 的异常情况交给后续拦截器处理
        }
        SysUser user = sysUserMapper.findByIdAny(userId);
        boolean deleted = user == null || (user.getDeleted() != null && user.getDeleted() == 1);
        if (deleted) {
            // ③ 用户已删：先注销会话（防死循环），再抛未登录异常 → 全局异常处理器转 401
            StpUtil.logout();
            throw new NotLoginException("账号已注销，请重新登录", NotLoginException.NOT_TOKEN, null);
        }
        // ④ 用户停用（整改 #3）：同样注销会话——"停用"必须即时生效，不能让旧会话继续用
        boolean disabled = user.getStatus() != null && user.getStatus() == 1;
        if (disabled) {
            StpUtil.logout();
            throw new NotLoginException("账号已停用，请联系管理员", NotLoginException.NOT_TOKEN, null);
        }
        // ⑤ 首次登录 / 管理员重置密码后：只放行改密与维持登录态所需的最小入口
        boolean mustChange = user.getMustChangePassword() != null && user.getMustChangePassword() == 1;
        if (mustChange && !isPasswordChangeAllowed(request)) {
            throw new BusinessException(ErrorCode.PASSWORD_CHANGE_REQUIRED);
        }
        return true;   // ⑥ 正常用户放行
    }

    private boolean isPasswordChangeAllowed(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            String uri = request.getRequestURI();
            String contextPath = request.getContextPath();
            path = uri != null && contextPath != null && uri.startsWith(contextPath)
                    ? uri.substring(contextPath.length()) : uri;
        }
        return path != null
                && (PASSWORD_CHANGE_WHITELIST.contains(path) || path.startsWith("/auth/login"));
    }
}