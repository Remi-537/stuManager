package com.kk.stumanager.modules.ai.tool;

import java.util.List;

/**
 * AI 工具执行上下文。
 *
 * 【为什么显式传 userId / roles】工具在 AI 的异步线程里执行，
 * Sa-Token 的 ThreadLocal 上下文不会跟过去；因此登录身份必须在请求线程解析好再传进来，
 * 绝不能在工具里再调 StpUtil（会拿不到登录态，甚至串号）。
 */
public record AiToolContext(Long userId, List<String> roles) {

    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
}
