package com.kk.stumanager.modules.dashboard.service;

import com.kk.stumanager.modules.dashboard.vo.DashboardVO;

/**
 * 仪表盘业务层（第 44 课⑦）。
 */
public interface DashboardService {

    /** 汇总当前登录人的首页数据（统计卡 + 待办 + 最新公告） */
    DashboardVO summary();
}
