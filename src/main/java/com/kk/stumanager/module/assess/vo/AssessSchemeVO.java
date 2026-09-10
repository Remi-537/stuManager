package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 测评方案响应模型
 *
 * <p>用于 GET /assess/scheme/page 分页列表项。方案全院统一，无数据范围条件。</p>
 *
 * <p>statusText 由 Service 用 AssessSchemeStatus 枚举翻译；indicatorCount 由 XML 相关子查询带出；
 * 权重明细不随列表返回——编辑时单独查 GET /assess/scheme/{id}/indicators（列表页不背明细，详情按需取）。</p>
 *
 * <p>第 23 课知识点：方案的一生是严格单向状态机 草稿(0) → 启用(1) → 锁定(2)，
 * 锁定 = 封卷（禁止改分/重算），不可逆。</p>
 */
@Data
public class AssessSchemeVO {

    /** 方案主键；数据来源：assess_scheme.id；非空 */
    private Long id;

    /** 方案名称，如「2025-2026学年第一学期综测」；格式 自由文本（≤100 字符）；数据来源：assess_scheme.name；非空 */
    private String name;

    /** 学年，如「2025-2026」；格式 字符串「起始年-结束年」；数据来源：assess_scheme.academic_year；非空 */
    private String academicYear;

    /** 学期：1上 2下；数据来源：assess_scheme.term；非空（建表默认 1） */
    private Integer term;

    /** 状态机：0草稿 1启用 2锁定（AssessSchemeStatus 枚举）；数据来源：assess_scheme.status；非空（新建方案固定为 0草稿） */
    private Integer status;

    /** 状态文案（草稿/启用/锁定）；数据来源：Service 用 AssessSchemeStatus.of(code).getText() 翻译；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 打分开放日期；格式 yyyy-MM-dd（LocalDate）；数据来源：assess_scheme.start_date；非空 */
    private LocalDate startDate;

    /** 打分截止日期（截止后才能计算）；格式 yyyy-MM-dd（LocalDate）；数据来源：assess_scheme.end_date；非空 */
    private LocalDate endDate;

    /** 配置的叶子指标数（列表页展示「含 N 项指标」）；数据来源：XML 相关子查询 COUNT(assess_scheme_indicator WHERE scheme_id = s.id)；非空（无指标时为 0） */
    private Integer indicatorCount;

    /** 创建时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：assess_scheme.create_time；非空 */
    private LocalDateTime createTime;

    /**
     * 方案权重明细行响应模型
     *
     * <p>GET /assess/scheme/{id}/indicators 的元素类型；Service 由中间表 assess_scheme_indicator 逐行转换并回查指标名/编码。
     * 仅编辑回显使用；全部叶子的 weight 之和必须等于 100（启用时校验）。</p>
     */
    @Data
    public static class IndicatorWeightVO {

        /** 叶子指标ID（→assess_indicator.id）；数据来源：assess_scheme_indicator.indicator_id；非空 */
        private Long indicatorId;

        /** 指标名称；数据来源：Service 按 indicatorId 回查 assess_indicator.name；指标已被删除时为常量「未知指标」（非 null） */
        private String indicatorName;

        /** 指标编码，如「IDEO-11」；数据来源：Service 按 indicatorId 回查 assess_indicator.code；指标已被删除时为常量「-」（非 null） */
        private String indicatorCode;

        /** 权重（百分数）；取值范围 0~100（DECIMAL(5,2)），同一方案全部叶子之和须 = 100；数据来源：assess_scheme_indicator.weight；非空 */
        private BigDecimal weight;
    }

    /** 权重明细；元素类型 IndicatorWeightVO；数据来源：Service（当前实现分页列表与详情接口均未填充该字段，恒为 null——权重走 GET /assess/scheme/{id}/indicators 返回权重行数组）（待确认：该字段是否废弃） */
    private List<IndicatorWeightVO> indicators;
}
