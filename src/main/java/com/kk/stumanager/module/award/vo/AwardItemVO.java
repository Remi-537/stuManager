package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 奖项 VO（分页列表项）。
 * 类型/级别/状态的中文文案由 Service 翻译（VO 不依赖枚举，与实体同一思路）。
 */
@Data
public class AwardItemVO {

    private Long id;

    private String itemName;

    /** 1奖学金 2荣誉称号 3单项奖 */
    private Integer itemType;

    /** 类型文案（Service 翻译） */
    private String itemTypeText;

    /** 1国家级 2省级 3校级 4院级 */
    private Integer awardLevel;

    /** 级别文案（Service 翻译） */
    private String awardLevelText;

    private BigDecimal amount;

    private Integer quota;

    private String academicYear;

    private LocalDate applyStart;

    private LocalDate applyEnd;

    private Long assessSchemeId;

    private Integer maxClassRank;

    private Integer maxCollegeRank;

    private Integer requireNoDiscipline;

    private Integer requireDifficulty;

    /** 状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消 */
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private String remark;

    /** 已申请人数（XML 子查询带出，便于列表一眼看出竞争程度） */
    private Integer appliedCount;

    private LocalDateTime createTime;
}
