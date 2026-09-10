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
    private Long id;

    /** 组织编号 */
    private String unitCode;

    /** 组织名称 */
    private String unitName;

    /** 类型：1社团 2学生会 */
    private Integer unitType;

    /** 类型文案（社团/学生会） */
    private String unitTypeText;

    /** 上级组织 ID，0=顶层 */
    private Long parentId;

    /** 上级组织名称（顶层为空） */
    private String parentName;

    /** 挂靠学院 ID */
    private Long collegeId;

    /** 挂靠学院名称 */
    private String collegeName;

    /** 指导老师（团委书记/指导老师，教师） */
    private String advisor;

    /** 组织简介 */
    private String description;

    /** 成立日期 */
    private LocalDate foundedDate;

    /** 状态：1正常 2已解散 */
    private Integer status;

    /** 状态文案（正常/已解散） */
    private String statusText;

    /** 负责人姓名（顿号拼接；含主席团与团委副书记） */
    private String leaderNames;

    /** 在册成员数 */
    private Integer memberCount;

    /** 排序号 */
    private Integer sort;

    /** 创建时间 */
    private LocalDateTime createTime;
}
