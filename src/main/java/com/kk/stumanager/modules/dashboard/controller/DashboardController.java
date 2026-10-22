package com.kk.stumanager.modules.dashboard.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.dashboard.service.DashboardService;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import com.kk.stumanager.modules.dashboard.vo.TodoCountVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 仪表盘 */
// 登录后首页：数字卡 + 最新公告；顶栏「我的待办」角标走本控制器的独立轻量接口。
@Slf4j
@Validated
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // 权限：仅需登录（本院所有成员都有首页；数字为本人学院口径，admin 为全校）。
    /**
     * 查首页汇总
     *
     * @param request 当前 HTTP 请求（用于记录访问日志，非业务参数）
     * @return 统一返回体，data 含本院党员/学生/教师数量、图表与最新 5 条公告
     */
    @SaCheckLogin
    @GetMapping("/summary")
    public Result<DashboardVO> summary(HttpServletRequest request) {
        log.info("用户[{}] 请求[首页汇总], IP地址为 {}",
                StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(dashboardService.summary());
    }

    // 权限：仅需登录。顶栏常驻角标用：只回三个数字，不带动公告列表，可被每一页反复取用。
    /**
     * 查待办角标数
     *
     * @param request 当前 HTTP 请求（用于记录访问日志，非业务参数）
     * @return 统一返回体，data 含请假待办数、组织待办数与合计（口径按登录人角色切换）
     */
    @SaCheckLogin
    @GetMapping("/todo-count")
    public Result<TodoCountVO> todoCount(HttpServletRequest request) {
        log.info("用户[{}] 请求[待办角标数], IP地址为 {}",
                StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(dashboardService.todoCount());
    }
}