package com.kk.stumanager.modules.org.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 组织实体（社团 / 学生会及其部门）。
 *
 * 对应表：org_unit。统一一张表两种类型（unit_type），学生会→部门的层级用 parent_id 自关联。
 * 注意：没有 leader_student_id 单列——正职可多人（主席团 3 人），
 * 负责人/团委副书记从 org_member（member_role IN (1,3)）推导，避免维护第二份事实。
 */
@Data
public class OrgUnit {

    /** 主键 */
    private Long id;

    /** 组织编号（唯一，如 CLUB_CS / SU_ORG） */
    private String unitCode;

    /** 组织名称 */
    private String unitName;

    /** 类型：1社团 2学生会（含其部门） */
    private Integer unitType;

    /** 上级组织 ID，0=顶层；学生会部门指向所属学生会 */
    private Long parentId;

    /** 挂靠学院 ID（edu_college.id，院级口径下必填） */
    private Long collegeId;

    /** 指导老师（团委书记/指导老师，教师） */
    private String advisor;

    /** 组织简介 */
    private String description;

    /** 成立日期 */
    private LocalDate foundedDate;

    /** 状态：1正常 2已解散 */
    private Integer status;

    /** 排序号 */
    private Integer sort;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间（每次修改自动刷新） */
    private LocalDateTime updateTime;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
