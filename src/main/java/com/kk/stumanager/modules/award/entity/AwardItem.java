package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 奖项实体：与 award_item 表一一对应。
 *
 * 【知识点①】金额为什么用 BigDecimal 而不是 double？
 *   奖金要参与统计（如"本院今年发放奖学金总额"），double 是二进制浮点，
 *   0.1 + 0.2 = 0.30000000000000004 这种误差累加后对不上账。
 *   BigDecimal 是十进制精确表示，且必须用**字符串构造**（new BigDecimal("8000.00")），
 *   用 double 构造（new BigDecimal(8000.00)）会把误差原样带进来。
 *
 * 【知识点②】评选条件为什么直接落在本表？
 *   条件是"一对一"的（一个奖项一套条件），拆成 award_condition 表只会多一次 JOIN；
 *   只有"一对多/多对多"才值得拆表（对比 assess_scheme_indicator 是真正的多对多）。
 *
 * 【知识点③】日期类型的选择：apply_start/apply_end 用 LocalDate（只到天，申报窗口按天算），
 *   create_time 用 LocalDateTime（精确到秒，审计时间线）。能用粗粒度就别用细粒度。
 */
@Data
public class AwardItem {

    /** 主键 */
    private Long id;

    /** 奖项名称，如 2025-2026学年国家奖学金 */
    private String itemName;

    /** 奖项类型：1奖学金 2荣誉称号 3单项奖 */
    private Integer itemType;

    /** 奖项级别：1国家级 2省级 3校级 4院级 */
    private Integer awardLevel;

    /** 奖金金额（荣誉称号=0.00） */
    private BigDecimal amount;

    /** 名额（获奖人数上限） */
    private Integer quota;

    /** 评选学年，如 2025-2026 */
    private String academicYear;

    /** 主办学院（第 43 课院级化：奖项按学院发布与可见，dean/书记恒本院，admin 建时必传） */
    private Long collegeId;

    /** 申报开始日期 */
    private LocalDate applyStart;

    /** 申报截止日期 */
    private LocalDate applyEnd;

    /** 综测方案ID（→assess_scheme.id；NULL=不要求综测排名） */
    private Long assessSchemeId;

    /** 班级排名要求（≤该值，NULL=不限） */
    private Integer maxClassRank;

    /** 学院排名要求（≤该值，NULL=不限） */
    private Integer maxCollegeRank;

    /** 是否要求无未解除处分：0否 1是 */
    private Integer requireNoDiscipline;

    /** 是否要求已通过困难认定：0否 1是 */
    private Integer requireDifficulty;

    /** 状态机：0草稿 1申报中 2学院初审中(历史) 3学院复审中(审核中) 4公示中 5已结束 6已取消 */
    private Integer status;

    /** 评选说明 */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
