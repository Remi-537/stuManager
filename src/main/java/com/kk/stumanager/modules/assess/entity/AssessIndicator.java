package com.kk.stumanager.modules.assess.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评指标实体：与 assess_indicator 表一一对应（树形两层）。
 * 一级（parent_id=0）仅分组展示；二级（叶子）是打分对象，max_score 为打分上限。
 *
 * 第 43 课口径：指标树**保持全校共享**——它是"指标标准库"（数据标准，无评审权限语义），
 * 不做院级化；院级化的是方案（assess_scheme.college_id），各院从同一标准库勾选自己的组合。
 */
@Data
public class AssessIndicator {

    /** 主键 */
    private Long id;

    /** 父指标ID（0=一级维度） */
    private Long parentId;

    /** 指标名称 */
    private String name;

    /** 指标编码（唯一，如 IDEO-11） */
    private String code;

    /** 层级：1一级维度 2二级叶子（打分对象） */
    private Integer level;

    /** 满分（仅叶子生效；统一 100 便于加权） */
    private BigDecimal maxScore;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
