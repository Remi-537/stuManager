package com.kk.stumanager.modules.dashboard.vo;

import lombok.Data;

/** 仪表盘图表的名称—数值数据点。 */
@Data
public class DashboardChartItemVO {
    private String name;
    private Long value;
}
