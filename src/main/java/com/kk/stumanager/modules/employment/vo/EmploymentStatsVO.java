package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

/**
 * 就业升学去向统计响应模型
 *
 * 按去向类型汇总（每生每年取最新有效记录），含人数与占比。
 */
@Data
public class EmploymentStatsVO {

    /** 去向类型：1升学 2入伍 3已就业 4考公 5未就业 */
    private Integer agreementType;

    /** 去向类型文案 */
    private String agreementTypeText;

    /** 该类型人数 */
    private Long count;

    /** 该类型占比（0~1） */
    private Double ratio;
}
