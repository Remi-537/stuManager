package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

/**
 * 就业协议班级总览（第 83 课）。
 *
 * 网签完成百分比 = 网签完成数 ÷ 班级人数（学生去重，取最新一条未作废且已确认记录）。
 */
@Data
public class EmploymentClassOverviewVO {

    /** 班级 ID；总计行为 null */
    private Long classId;

    /** 班级名称；总计行为「总数」 */
    private String className;

    /** 班主任（= 班级辅导员姓名）；无则 — */
    private String counselorName;

    /** 班级人数（该班未删除学生数） */
    private long studentCount;

    /** 申请纸质就业协议数（最新记录 stage>=1 的学生数） */
    private long appliedCount;

    /** 网签完成数（最新记录 stage=2 的学生数） */
    private long completedCount;

    /** 个体工商户数量（网签完成且单位性质=个体工商户的学生数） */
    private long individualCount;

    /** 网签完成百分比（0~1，保留两位小数） */
    private double completeRate;
}
