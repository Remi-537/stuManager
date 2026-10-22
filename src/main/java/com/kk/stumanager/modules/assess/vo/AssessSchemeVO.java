package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 测评方案响应模型
 *
 * 用于 GET /assess/scheme/page 分页列表项。第 43 课"方案院级化"：
 * 方案带归属学院（列表 JOIN edu_college 回显），列表按角色收敛到本院。
 *
 * statusText 由 Service 用枚举翻译；indicatorCount 由联表子查询带出；
 * 权重明细不随列表返回——编辑时单独查 GET /assess/scheme/{id}/indicators。
 *
 * 方案状态机单向不可逆：草稿(0) → 启用(1) → 锁定(2)，锁定即封卷（禁止改分/重算）。
 */
@Data
public class AssessSchemeVO {

    /** 方案ID */
    /** 记录ID */
    private Long id;

    /** 归属学院 ID（第 43 课：方案院级化，建方案时按角色口径落库） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 归属学院名称（联表 edu_college 带出；学院被删或异常时为 null） */
    /** 学院名称 */
    private String collegeName;

    /** 方案名称，如「2025-2026学年第一学期综测」（≤100 字） */
    /** 姓名 */
    private String name;

    /** 学年，如「2025-2026」 */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 学期：1上 2下 */
    /** 业务字段：term */
    private Integer term;

    /** 状态：0草稿 1启用 2锁定 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（草稿/启用/锁定）；未回填时为 null */
    /** 状态文案 */
    private String statusText;

    /** 打分开始日期（yyyy-MM-dd） */
    /** 业务字段：startDate */
    private LocalDate startDate;

    /** 打分截止日期（yyyy-MM-dd，截止后才能计算） */
    /** 业务字段：endDate */
    private LocalDate endDate;

    /** 已配置的叶子指标数（无指标时为 0） */
    /** 业务字段：indicatorCount */
    private Integer indicatorCount;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /**
     * 方案权重明细行响应模型
     *
     * GET /assess/scheme/{id}/indicators 的元素类型；仅编辑回显使用。
     * 全部叶子的权重之和须为 100（启用时校验）。
     */
    @Data
    public static class IndicatorWeightVO {

        /** 叶子指标ID */
        /** 业务字段：indicatorId */
        private Long indicatorId;

        /** 指标名称；指标已被删除时为常量「未知指标」 */
        /** 业务字段：indicatorName */
        private String indicatorName;

        /** 指标编码，如「IDEO-11」；指标已被删除时为常量「-」 */
        /** 业务字段：indicatorCode */
        private String indicatorCode;

        /** 权重（百分数，0~100）；同一方案全部叶子之和须为 100 */
        /** 业务字段：weight */
        private BigDecimal weight;
    }

    /** 权重明细；当前接口未填充，恒为 null（权重走「查询方案权重明细」接口；待确认：该字段是否废弃） */
    /** 业务字段：indicators */
    private List<IndicatorWeightVO> indicators;
}
