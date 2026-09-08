package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 指标树节点 VO（前端 el-tree / 分组下拉直接可用）。
 * 组树在 Service 内存完成（findAll 一次 → 按 parentId 分组 → 挂 children）。
 */
@Data
public class AssessIndicatorVO {

    private Long id;

    private Long parentId;

    private String name;

    private String code;

    /** 层级：1一级维度 2二级叶子（打分对象） */
    private Integer level;

    /** 满分（仅叶子生效） */
    private BigDecimal maxScore;

    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 子指标（仅一级维度有；叶子恒为空列表） */
    private List<AssessIndicatorVO> children;
}
