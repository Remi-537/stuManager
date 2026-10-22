package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.util.List;

/**
 * 入党发展流程详情响应模型
 *
 * 教师端详情（GET /party/develop/{profileId}）与学生端（GET /party/my/develop）共用。
 * stages 恒为五阶段全量矩阵（含未到阶段与其历史材料），前端按 status 渲染"已完成/进行中/待审/未到"。
 */
@Data
public class PartyDevelopDetailVO {

    /** 党团档案 ID */
    /** 业务字段：profileId */
    private Long profileId;

    /** 学生姓名 */
    /** 学生姓名 */
    private String studentName;

    /** 学号 */
    /** 学号 */
    private String studentNo;

    /** 学院名称 */
    /** 学院名称 */
    private String collegeName;

    /** 推导身份文案（入党申请人/入党积极分子/发展对象/发展对象（接收审批中）/预备党员/正式党员） */
    /** 业务字段：derivedIdentityText */
    private String derivedIdentityText;

    /** 当前阶段码：1~5；正式党员（存量 6 行或转正完成）时为 6；无流程行时为 null */
    /** 业务字段：currentStage */
    private Integer currentStage;

    /** 当前阶段名称（PartyStage 文案）；currentStage 为 null 时为 null */
    /** 业务字段：currentStageText */
    private String currentStageText;

    /** 当前阶段状态：0进行中 1已提交待审 2已通过已推进；无进行中/待审行时为 null */
    /** 业务字段：currentStageStatus */
    private Integer currentStageStatus;

    /** 是否已是正式党员（阶段5已通过推进 或 存量 stage=6 终态行） */
    /** 业务字段：finished */
    private boolean finished;

    /** 五阶段全量矩阵（stage 升序，各阶段内步骤按 sort 升序） */
    /** 业务字段：stages */
    private List<PartyDevelopStageVO> stages;
}
