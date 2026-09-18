package com.kk.stumanager.modules.dashboard.service;

import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import com.kk.stumanager.modules.dashboard.vo.TodoCountVO;

/**
 * 仪表盘业务层（第 44 课⑦）。
 */
public interface DashboardService {

    /** 汇总当前登录人的首页数字卡与最新公告 */
    DashboardVO summary();

    /**
     * 顶栏「我的待办」角标数量（按登录人角色口径）。
     *
     * 与 summary 分家的原因：角标在应用外壳上常驻每一页，
     * 不能为了一个数字去拉整页汇总（含公告列表）。
     */
    TodoCountVO todoCount();
}