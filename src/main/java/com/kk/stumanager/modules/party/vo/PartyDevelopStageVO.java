package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.util.List;

/**
 * 入党发展流程阶段节点模型
 *
 * 发展详情的五大阶段矩阵之一；五阶段全量返回（含未到阶段），前端据 status 渲染进度。
 */
@Data
public class PartyDevelopStageVO {

    /** 阶段码：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正 */
    /** 业务字段：stage */
    private Integer stage;

    /** 阶段名称（PartyStage 文案，如「预备党员的接收」） */
    /** 业务字段：stageText */
    private String stageText;

    /** 阶段状态：0进行中 1已提交待审 2已通过已推进；null=该阶段尚未开始（未到） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 本阶段步骤清单（按阶段内排序） */
    /** 业务字段：steps */
    private List<PartyDevelopStepVO> steps;
}
