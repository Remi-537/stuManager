package com.kk.stumanager.common.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import com.kk.stumanager.common.security.UserStatusInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册两个拦截器（顺序敏感）。
 *
 * - SaInterceptor（order 1）：Sa-Token 注解校验（@SaCheckLogin/@SaCheckPermission 等），
 *       未注册则注解形同虚设（第 5 课踩坑）；
 * - UserStatusInterceptor（order 2）：兜底校验"已登录用户是否被软删"，
 *       已删 → 强制登出 + 401（防残留会话钻 @SaCheckLogin 端点的空子）。
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    private final UserStatusInterceptor userStatusInterceptor;

    public SaTokenConfig(UserStatusInterceptor userStatusInterceptor) {
        this.userStatusInterceptor = userStatusInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 第一道：Sa-Token 注解校验
        // /error 必须排除：错误转发（ERROR dispatch）时 Sa-Token 上下文未初始化，
        // 拦截器再调 StpUtil 会抛 SaTokenContextException，把真正的业务异常盖住。
        registry.addInterceptor(new SaInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns("/error")
                .order(1);
        // 第二道：软删用户残留会话兜底（晚于 SaInterceptor 执行）
        registry.addInterceptor(userStatusInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/error")
                .order(2);
    }
}
