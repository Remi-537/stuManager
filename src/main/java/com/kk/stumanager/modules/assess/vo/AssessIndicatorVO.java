package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 指标树节点响应模型
 *
 * 用于 GET /assess/indicator/tree，前端树/分组下拉可直接使用（一级维度挂 children）。
 *
 * 组树在 Service 内存完成：一次全查后按 parentId 分组，把二级叶子挂到对应一级维度下；指标库体量小，不做递归查询。
 */
@Data
public class AssessIndicatorVO {

    /** 指标ID */
    private Long id;

    /** 父指标ID；0=一级维度，非 0=所属一级维度的ID */
    private Long parentId;

    /** 指标名称 */
    private String name;

    /** 指标编码（全局唯一），如「IDEO-11」 */
    private String code;

    /** 层级：1一级维度 2二级叶子（打分对象） */
    private Integer level;

    /** 满分（仅叶子生效，统一 100 便于加权） */
    private BigDecimal maxScore;

    /** 显示排序，越小越靠前 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 子指标（二级叶子）；无记录时为空数组 */
    private List<AssessIndicatorVO> children;
}
