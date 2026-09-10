package com.kk.stumanager.modules.org.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 组织成员实体。
 *
 * 对应表：org_member。成员身份存业务表（身份不是角色）；
 * uk_unit_student 是"防重复入社"的最后一道闸门（与 act_signup 同款套路）。
 * 退出不删行（status=2 + quit_date），保留入社/退社痕迹便于统计。
 */
@Data
public class OrgMember {

    /** 主键 */
    private Long id;

    /** 组织 ID（org_unit.id） */
    private Long unitId;

    /** 学生档案 ID（stu_student.id，与全项目口径一致，不是 sys_user.id） */
    private Long studentId;

    /** 身份：1正职(可多人) 2副职 3团委副书记 4干事 5成员 */
    private Integer memberRole;

    /** 加入日期 */
    private LocalDate joinDate;

    /** 退出日期（在册时为空） */
    private LocalDate quitDate;

    /** 状态：1在册 2已退出 */
    private Integer status;

    /** 备注（可记具体称谓，如"宣传部部长"） */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
