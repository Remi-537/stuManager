package com.kk.stumanager.modules.party.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 党团员档案实体：与 party_profile 表一一对应（一学生一行，UNIQUE 兜底）。
 */
@Data
public class PartyProfile {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id；教师档案为 NULL，第 29 课整改 18） */
    private Long studentId;

    /** 人员类型：1教师 2学生（第 29 课整改 18：党团档案支持教师） */
    private Integer personType;

    /** 登录账号ID（→sys_user.id；教师档案必填） */
    private Long userId;

    /** 档案身份码：1党员 2预备党员 3团员（PartyProfileType 枚举） */
    private Integer profileType;

    /** 所在支部，如 计算机学院学生第一党支部 */
    private String branchName;

    /** 入团/入党日期 */
    private LocalDate joinDate;

    /** 备注 */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
