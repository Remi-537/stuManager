package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

/**
 * 就业升学统计响应模型
 *
 * 按去向类型汇总，含总人数与各类型占比。
 */
@Data
public class EmploymentStatsVO {

    /** 去向类型：1就业 2升学 3考公 4创业 5待就业 6其他 */
    private Integer destinationType;

    /** 去向类型文案 */
    private String destinationTypeText;

    /** 该类型人数 */
    private Long count;

    /** 该类型占比（0~1，已确认记录中） */
    private Double ratio;
}