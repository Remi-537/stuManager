package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 组织详情（组织架构 tab 右侧详情卡片）
 */
@Data
public class OrgUnitVO {

    /** 组织 ID */
    /** 记录ID */
    private Long id;

    /** 组织编号 */
    /** 业务字段：unitCode */
    private String unitCode;

    /** 组织名称 */
    /** 业务字段：unitName */
    private String unitName;

    /** 类型：1社团 2学生会 */
    /** 业务字段：unitType */
    private Integer unitType;

    /** 类型文案（社团/学生会） */
    /** 业务字段：unitTypeText */
    private String unitTypeText;

    /** 上级组织 ID，0=顶层 */
    /** 业务字段：parentId */
    private Long parentId;

    /** 上级组织名称（顶层为空） */
    /** 业务字段：parentName */
    private String parentName;

    /** 挂靠学院 ID */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 挂靠学院名称 */
    /** 学院名称 */
    private String collegeName;

    /** 指导老师（团委书记/指导老师，教师） */
    /** 业务字段：advisor */
    private String advisor;

    /** 组织简介 */
    /** 业务字段：description */
    private String description;

    /** 成立日期 */
    /** 业务字段：foundedDate */
    private LocalDate foundedDate;

    /** 状态：1正常 2已解散 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（正常/已解散） */
    /** 状态文案 */
    private String statusText;

    /** 负责人姓名（顿号拼接；含主席团与团委副书记） */
    /** 业务字段：leaderNames */
    private String leaderNames;

    /** 在册成员数 */
    /** 业务字段：memberCount */
    private Integer memberCount;

    /** 排序号 */
    /** 显示顺序 */
    private Integer sort;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
