package com.kk.stumanager.modules.leave.vo;

import lombok.Data;

/**
 * 有权限审批人响应模型（请假流程图用）。
 *
 * 对应接口：GET /leave/apply/{id}/approvers。
 *
 * 【语义】这里回答的是"这一单**谁有权限批**"，不是"谁已经批过"（后者看审批留痕接口）。
 * 名单来源 = 管理员在系统管理里配置的审批角色（sys_config: leave.approval.levelN.roles）
 *           + 该角色的数据范围（辅导员=本班、院长/书记=本院、管理员=全量）
 *           + Service 角色闸里硬编码的兜底（dean / admin）。
 *
 * 【为什么带 sourceText】同一条记录可能有多个可审批人（责任人 + 兜底），
 * 只说名字会让人误以为"名单里的人都能随便批"；sourceText 说明"为什么他有权限"。
 */
@Data
public class LeaveApproverVO {

    /** 审批级别：1 一级（辅导员审批）2 二级（学工书记审批） */
    /** 业务字段：level */
    private Integer level;

    /** 级别文案（如 辅导员审批 / 学工书记审批；由 Java 侧的级别定义翻译） */
    /** 业务字段：levelText */
    private String levelText;

    /** 该人在本级别的角色编码（如 counselor） */
    /** 业务字段：roleCode */
    private String roleCode;

    /** 角色名称（来自 sys_role.role_name，如 辅导员） */
    /** 业务字段：roleText */
    private String roleText;

    /** 用户ID */
    /** 业务字段：userId */
    private Long userId;

    /** 用户姓名 */
    /** 业务字段：realName */
    private String realName;

    /** 权限来源说明（如 本班辅导员 / 本院院长 / 系统管理员） */
    /** 业务字段：sourceText */
    private String sourceText;

    /** 0 = 配置角色对应的责任人；1 = 角色闸兜底（院长/管理员） */
    /** 业务字段：fallback */
    private Integer fallback;
}
