package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 奖项响应模型
 *
 * <p>用于 GET /award/item/page 分页列表项。奖项是「全校发布」的数据，不按学院过滤，无数据范围字段。</p>
 *
 * <p>appliedCount 由 XML 相关子查询带出；类型/级别/状态的中文文案由 Service 翻译
 * （VO 不依赖枚举，与实体同一思路：code 进库、text 出库）。</p>
 *
 * <p>第 25 课知识点：奖项状态机主干单向 + 一条「取消」旁路——
 * 草稿(0) → 申报中(1) → 学院审核中(2) → 学校审定中(3) → 公示中(4) → 已结束(5)，
 * 其中申报中/学院审核中/学校审定中 可 → 已取消(6)；进入公示(4)后不再允许取消（名单已公开）。</p>
 */
@Data
public class AwardItemVO {

    /** 奖项主键；数据来源：award_item.id；非空 */
    private Long id;

    /** 奖项名称，如「2025-2026学年国家奖学金」；数据来源：award_item.item_name；非空 */
    private String itemName;

    /** 奖项类型：1奖学金 2荣誉称号 3单项奖；数据来源：award_item.item_type；非空 */
    private Integer itemType;

    /** 类型文案（奖学金/荣誉称号/单项奖）；数据来源：Service 按 itemType 用 switch 常量翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String itemTypeText;

    /** 奖项级别：1国家级 2省级 3校级 4院级；数据来源：award_item.award_level；非空 */
    private Integer awardLevel;

    /** 级别文案（国家级/省级/校级/院级）；数据来源：Service 按 awardLevel 用 switch 常量翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String awardLevelText;

    /** 奖金金额；取值范围 ≥0（DECIMAL(10,2)，荣誉称号为 0.00）；数据来源：award_item.amount；非空 */
    private BigDecimal amount;

    /** 名额（获奖人数上限）；取值范围 ≥1；数据来源：award_item.quota；非空 */
    private Integer quota;

    /** 评选学年，如「2025-2026」；格式 字符串「起始年-结束年」；数据来源：award_item.academic_year；非空 */
    private String academicYear;

    /** 申报开始日期；格式 yyyy-MM-dd（LocalDate）；数据来源：award_item.apply_start；非空 */
    private LocalDate applyStart;

    /** 申报截止日期；格式 yyyy-MM-dd（LocalDate）；数据来源：award_item.apply_end；非空 */
    private LocalDate applyEnd;

    /** 综测方案ID（→assess_scheme.id）；数据来源：award_item.assess_scheme_id；可空（null = 该奖项不要求综测排名） */
    private Long assessSchemeId;

    /** 班级排名要求（申报资格线，名次 ≤ 该值）；取值范围 ≥1；数据来源：award_item.max_class_rank；可空（null = 不限） */
    private Integer maxClassRank;

    /** 学院排名要求（申报资格线，名次 ≤ 该值）；取值范围 ≥1；数据来源：award_item.max_college_rank；可空（null = 不限） */
    private Integer maxCollegeRank;

    /** 是否要求无未解除处分：0否 1是；数据来源：award_item.require_no_discipline；非空（建表默认 0） */
    private Integer requireNoDiscipline;

    /** 是否要求已通过困难认定：0否 1是；数据来源：award_item.require_difficulty；非空（建表默认 0） */
    private Integer requireDifficulty;

    /** 状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消（AwardItemStatus 枚举）；数据来源：award_item.status；非空（新建奖项固定为 0草稿） */
    private Integer status;

    /** 状态文案（草稿/申报中/学院审核中/学校审定中/公示中/已结束/已取消）；数据来源：Service 用 AwardItemStatus.of(code).getText() 翻译；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 评选说明；数据来源：award_item.remark；可空 */
    private String remark;

    /** 已申请人数（XML 相关子查询带出，便于列表一眼看出竞争程度）；数据来源：COUNT(award_application WHERE item_id = i.id AND deleted = 0)；非空（无人申报时为 0） */
    private Integer appliedCount;

    /** 创建时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：award_item.create_time；非空 */
    private LocalDateTime createTime;
}
