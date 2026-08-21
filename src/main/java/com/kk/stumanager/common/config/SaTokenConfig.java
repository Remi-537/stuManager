package com.kk.stumanager.common.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册 Sa-Token 拦截器（关键！）。
 *
 * <p>第 5 课踩坑记录：Sa-Token 的注解（@SaCheckLogin / @SaCheckRole / @SaCheckPermission）
 * <b>必须依赖 SaInterceptor 拦截器才生效</b>——只加注解不注册拦截器，注解形同虚设，
 * 接口照样被所有人访问（这就是刚才测试里"未登录也能访问角色列表"的原因）。</p>
 *
 * <p>SaInterceptor 默认开启「注解校验」：请求进来时检查目标 Controller 方法上有没有
 * Sa-Token 注解，有就校验登录态/角色/权限，不通过直接抛异常（由全局异常处理器转 401/403）。</p>
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 拦截全部路径：只有带注解的方法会被校验，其余放行
        registry.addInterceptor(new SaInterceptor()).addPathPatterns("/**");
    }
}
