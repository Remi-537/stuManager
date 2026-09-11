package com.kk.stumanager.modules.aid.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资助项目实体：与 aid_fund_item 表一一对应。
 * 字段类型对应：BIGINT→Long、VARCHAR→String、TINYINT→Integer、
 * DECIMAL(10,2)→BigDecimal（金额精确到分，绝不用 double）、DATE→LocalDate、DATETIME→LocalDateTime。
 */
@Data
public class AidFundItem {

    /** 主键 */
    private Long id;

    /** 项目名称 */
    private String itemName;

    /** 项目类型（字典 fund_type 编码） */
    private String fundType;

    /** 学年，如 2025-2026 */
    private String academicYear;

    /** 主办学院（第 43 课项目院级化：书记/辅导员建项目自动本院，admin 必传） */
    private Long collegeId;

    /** 主办学院名称（非库列：仅列表 LEFT JOIN edu_college 回显用） */
    private String collegeName;

    /** 名额（人），0=不限 */
    private Integer quota;

    /** 人均金额（元） */
    private BigDecimal amount;

    /** 所需困难等级（字典 difficulty_level；null=不限） */
    private String difficultyLevel;

    /** 申请开始日期 */
    private LocalDate startDate;

    /** 申请截止日期 */
    private LocalDate endDate;

    /** 状态机：0草稿 1报名中 2评审中 3已结束（AidFundStatus 枚举） */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
