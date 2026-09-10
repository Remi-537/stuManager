package com.kk.stumanager.modules.assess.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 测评方案实体：与 assess_scheme 表一一对应。
 * 一个方案 = 某学年某学期的一次综测；状态机 草稿→启用→锁定 单向。
 */
@Data
public class AssessScheme {

    /** 主键 */
    private Long id;

    /** 方案名称，如 2025-2026学年第一学期综测 */
    private String name;

    /** 学年，如 2025-2026 */
    private String academicYear;

    /** 学期：1上 2下 */
    private Integer term;

    /** 状态机：0草稿 1启用 2锁定（AssessSchemeStatus 枚举） */
    private Integer status;

    /** 打分开放日期 */
    private LocalDate startDate;

    /** 打分截止日期（截止后才能计算） */
    private LocalDate endDate;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 配置的叶子指标数（XML 相关子查询带出；非库列，仅查询展示用） */
    private Integer indicatorCount;

    /** 创建时间 */
    private LocalDateTime createTime;
}
