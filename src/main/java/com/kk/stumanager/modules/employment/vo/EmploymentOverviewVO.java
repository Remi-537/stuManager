package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

import java.util.List;

/**
 * 就业协议总览结果（班级列表 + 总计行）。
 */
@Data
public class EmploymentOverviewVO {

    /** 毕业年份 */
    private String graduateYear;

    /** 班级明细 */
    private List<EmploymentClassOverviewVO> records;

    /** 总计行（className=「总数」） */
    private EmploymentClassOverviewVO total;
}
