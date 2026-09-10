package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 我的组织（学生端"我的组织"页卡片）
 */
@Data
public class MyOrgVO {

    /** 组织 ID */
    private Long unitId;

    /** 组织编号 */
    private String unitCode;

    /** 组织名称 */
    private String unitName;

    /** 类型：1社团 2学生会 */
    private Integer unitType;

    /** 类型文案（社团/学生会） */
    private String unitTypeText;

    /** 挂靠学院名称 */
    private String collegeName;

    /** 我的身份：1正职 2副职 3团委副书记 4干事 5成员 */
    private Integer myRole;

    /** 我的身份文案（负责人/副职/团委副书记/干事/成员） */
    private String myRoleText;

    /** 在册成员数 */
    private Integer memberCount;

    /** 我的加入日期 */
    private LocalDate joinDate;
}
