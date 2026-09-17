package com.kk.stumanager.modules.dashboard.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.dashboard.service.DashboardService;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import jakarta.servlet.http.HttpServletRequest;
import com.kk.stumanager.common.utils.IPUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 仪表盘 */
// 登录后首页：统计卡 + 按角色口径的待办 + 最新公告。
@Slf4j
@Validated
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // 权限：仅需登录（所有角色都有首页；数字按登录人角色口径统计）。
    /**
     * 查首页汇总
     *
     * @return 统一返回体，data 含教师/学生/社团/学生会数量、请假与组织待办、未读消息数、最新 5 条公告
     */
    @SaCheckLogin
    @GetMapping("/summary")
    public Result<DashboardVO> summary(HttpServletRequest request) {
        log.info("用户[{}] 请求[首页汇总], IP地址为 {}",
                cn.dev33.satoken.stp.StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(dashboardService.summary());
    }
}
