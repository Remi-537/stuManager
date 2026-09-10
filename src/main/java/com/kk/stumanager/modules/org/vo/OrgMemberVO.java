package com.kk.stumanager.modules.org.vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 组织成员行（成员列表 / 成员抽屉）
 */
@Data
public class OrgMemberVO {

    /** 成员行 ID */
    private Long id;

    /** 组织 ID */
    private Long unitId;

    /** 学生档案 ID */
    private Long studentId;

    /** 学生姓名 */
    private String studentName;

    /** 学号（sys_user.user_no，未编学号为空） */
    private String studentNo;

    /** 班级名称（未分班为空） */
    private String className;

    /** 身份：1正职 2副职 3团委副书记 4干事 5成员 */
    private Integer memberRole;

    /** 身份文案（负责人/副职/团委副书记/干事/成员） */
    private String memberRoleText;

    /** 加入日期 */
    private LocalDate joinDate;

    /** 退出日期（在册为空） */
    private LocalDate quitDate;

    /** 状态：1在册 2已退出 */
    private Integer status;

    /** 状态文案（在册/已退出） */
    private String statusText;

    /** 备注（可记具体称谓） */
    private String remark;
}
