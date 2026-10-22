package com.kk.stumanager.modules.party.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 党团档案实体：与 party_profile 表一一对应（一名学生每个档案类型至多一行，
 * uk_student_type(student_id, profile_type) 兜底——第 49 课起团员档案与入党流程档案可并存）。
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

    /** 档案类型码：1入党流程 3团员（PartyProfileType 枚举；2 已废弃仅供存量翻译，身份由流程推导） */
    private Integer profileType;

    /**
     * 教师档案的起始/当前阶段（1~6）。
     *
     * <p>教师没有 stu_student.id，不能复用按学生挂载的 party_process；
     * 因此教师阶段直接落在档案上，只用于建档补录与列表/详情展示。
     * 学生档案该字段为 null，阶段始终以 party_process 为准。</p>
     */
    private Integer currentStage;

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
