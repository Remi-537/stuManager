package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 指标树节点响应模型
 *
 * <p>用于 GET /assess/indicator/tree，前端 el-tree / 分组下拉可直接使用（一级维度挂 children）。</p>
 *
 * <p>组树在 Service 内存完成：findAll 一次（按 sort、id 升序）→ 按 parentId 分组 → 把二级叶子挂到对应一级维度下。
 * 指标库体量小，不做递归 SQL。</p>
 *
 * <p>第 23 课知识点：树形数据 = 一次全查 + 内存分组；groupingBy 是「分组器不是排序器」，
 * 组内顺序由 findAll 的 ORDER BY sort ASC, id ASC 保证。</p>
 */
@Data
public class AssessIndicatorVO {

    /** 指标主键（assess_indicator.id）；数据来源：assess_indicator.id；非空 */
    private Long id;

    /** 父指标ID；取值 0=一级维度，非 0=所属一级维度的ID；数据来源：assess_indicator.parent_id；非空（一级维度为 0） */
    private Long parentId;

    /** 指标名称；数据来源：assess_indicator.name；非空 */
    private String name;

    /** 指标编码（唯一），如「IDEO-11」；数据来源：assess_indicator.code；非空 */
    private String code;

    /** 层级：1一级维度 2二级叶子（打分对象）；数据来源：assess_indicator.level；非空（由 Service 按 parentId 推导，最多两级） */
    private Integer level;

    /** 满分（仅叶子生效，统一 100 便于加权）；取值范围 0~100（DECIMAL(5,2)）；数据来源：assess_indicator.max_score；非空 */
    private BigDecimal maxScore;

    /** 显示排序；格式 整数（升序，越小越靠前）；数据来源：assess_indicator.sort；非空（建档默认 0） */
    private Integer sort;

    /** 状态：0正常 1停用；数据来源：assess_indicator.status；非空（建表默认 0） */
    private Integer status;

    /** 子指标；元素类型 AssessIndicatorVO（二级叶子）；数据来源：Service 内存按 parentId 分组挂载；一级维度无子指标时为空数组，叶子恒为空数组（恒非 null） */
    private List<AssessIndicatorVO> children;
}
