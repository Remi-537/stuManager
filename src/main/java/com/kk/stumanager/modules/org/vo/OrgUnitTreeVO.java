package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.util.List;

/**
 * 组织树节点（组织架构 tab 的树数据源）
 *
 * 负责人由成员表推导（正职+团委副书记，顿号拼接），不在 org_unit 落单列；
 * children 由 Service 组装（XML 平铺返回，叶子节点 children 为空列表）。
 */
@Data
public class OrgUnitTreeVO {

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

    /** 挂靠学院 ID */
    private Long collegeId;

    /** 挂靠学院名称 */
    private String collegeName;

    /** 指导老师（团委书记/指导老师，教师） */
    private String advisor;

    /** 组织简介（分类页卡片展示用） */
    private String description;

    /** 状态：1正常 2已解散 */
    private Integer status;

    /** 状态文案（正常/已解散） */
    private String statusText;

    /** 负责人姓名（顿号拼接；含主席团与团委副书记） */
    private String leaderNames;

    /** 在册成员数 */
    private Integer memberCount;

    /** 下级组织（叶子为空列表） */
    private List<OrgUnitTreeVO> children;
}
