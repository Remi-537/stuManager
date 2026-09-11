package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 奖项响应模型
 *
 * 用于 GET /award/item/page 分页列表项。第 43 课"奖项院级化"后按主办学院过滤（admin 全量、其余角色本院）。
 *
 * appliedCount 由子查询统计带出；类型/级别/状态的中文文案由 Service 翻译。
 *
 * 状态机主干单向 + 一条「取消」旁路（第 44 课项 9 单级审核后）：
 * 草稿(0) → 申报中(1) →（开始审核）→ 学院复审中(3) → 公示中(4) → 已结束(5)，
 * 其中申报中/学院初审中(历史)/学院复审中 可 → 已取消(6)；
 * 进入公示(4)后不再允许取消（名单已公开）。
 */
@Data
public class AwardItemVO {

    /** 奖项主键 */
    private Long id;

    /** 奖项名称，如「2025-2026学年国家奖学金」 */
    private String itemName;

    /** 奖项类型：1奖学金 2荣誉称号 3单项奖 */
    private Integer itemType;

    /** 类型文案：奖学金/荣誉称号/单项奖；未回填时为 null */
    private String itemTypeText;

    /** 奖项级别：1国家级 2省级 3校级 4院级 */
    private Integer awardLevel;

    /** 级别文案：国家级/省级/校级/院级；未回填时为 null */
    private String awardLevelText;

    /** 奖金金额，≥0；荣誉称号为 0 */
    private BigDecimal amount;

    /** 名额（获奖人数上限），≥1 */
    private Integer quota;

    /** 评选学年，如「2025-2026」 */
    private String academicYear;

    /** 主办学院 ID（第 43 课院级化） */
    private Long collegeId;

    /** 主办学院名称（XML JOIN edu_college 带出） */
    private String collegeName;

    /** 申报开始日期，格式 yyyy-MM-dd */
    private LocalDate applyStart;

    /** 申报截止日期，格式 yyyy-MM-dd */
    private LocalDate applyEnd;

    /** 综测方案ID；null = 该奖项不要求综测排名 */
    private Long assessSchemeId;

    /** 班级排名要求（申报资格线，名次 ≤ 该值）；null = 不限 */
    private Integer maxClassRank;

    /** 学院排名要求（申报资格线，名次 ≤ 该值）；null = 不限 */
    private Integer maxCollegeRank;

    /** 是否要求无未解除处分：0否 1是 */
    private Integer requireNoDiscipline;

    /** 是否要求已通过困难认定：0否 1是 */
    private Integer requireDifficulty;

    /** 状态：0草稿 1申报中 2学院初审中(历史) 3学院复审中(审核中) 4公示中 5已结束 6已取消 */
    private Integer status;

    /** 状态文案：草稿/申报中/学院初审中/学院复审中/公示中/已结束/已取消；未回填时为 null */
    private String statusText;

    /** 评选说明；可空 */
    private String remark;

    /** 已申请人数；子查询统计，未过滤逻辑删除，无人申报时为 0 */
    private Integer appliedCount;

    /** 创建时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
