package com.kk.stumanager.modules.dashboard.vo;

import lombok.Data;

/** 仪表盘图表的名称—数值数据点。 */
@Data
public class DashboardChartItemVO {
    /** 图表分组名称 */
    private String name;
    /** 统计数量 */
    private Long value;
}
