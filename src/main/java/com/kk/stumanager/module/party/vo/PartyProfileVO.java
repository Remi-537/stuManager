package com.kk.stumanager.module.party.vo;

// ============================================================
// 第 17 课 · 档案出参 VO
// 【知识点】studentName/className 由 XML JOIN 带出；
// currentStage（进行中阶段）由 LEFT JOIN 最新"进行中"流程行带出；
// profileTypeText/currentStageText 由 Service 枚举翻译。
// ============================================================
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class PartyProfileVO {

    private Long id;

    private Long studentId;

    // 人员类型：1教师 2学生
    private Integer personType;

    // 人员类型文案（Service 翻译）
    private String personTypeText;

    // 姓名（学生取 stu_student.name，教师取 sys_user.real_name；第 29 课整改 18）
    private String personName;

    // 学生姓名（JOIN stu_student；保留兼容）
    private String studentName;

    // 班级名称（JOIN edu_class）
    private String className;

    // 档案身份码
    private Integer profileType;

    // 档案身份文案（Service 翻译）
    private String profileTypeText;

    // 支部名称
    private String branchName;

    // 入团/入党日期
    private LocalDate joinDate;

    // 备注
    private String remark;

    // 当前所处阶段码（进行中的流程行；null=未开始）
    private Integer currentStage;

    // 当前阶段文案（Service 翻译）
    private String currentStageText;

    private LocalDateTime createTime;
}
