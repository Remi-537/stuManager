package com.kk.stumanager.module.party.vo;

// ============================================================
// 第 17 课 · 档案出参 VO
// 类声明已写好；字段由你写。
// 【知识点】studentName/className 由 XML JOIN 带出；
// currentStage（进行中阶段）由 LEFT JOIN 最新"进行中"流程行带出；
// profileTypeText/currentStageText 由 Service 枚举翻译。
// ============================================================
import lombok.Data;

@Data
public class PartyProfileVO {

    // 主键
    // private Long id;

    // 学生档案ID
    // private Long studentId;

    // 学生姓名（JOIN stu_student）
    // private String studentName;

    // 班级名称（JOIN edu_class）
    // private String className;

    // 档案身份码
    // private Integer profileType;

    // 档案身份文案（Service 翻译）
    // private String profileTypeText;

    // 支部名称
    // private String branchName;

    // 入团/入党日期
    // private java.time.LocalDate joinDate;

    // 备注
    // private String remark;

    // 当前所处阶段码（LEFT JOIN 进行中的流程行）
    // private Integer currentStage;

    // 当前阶段文案（Service 翻译；null=未开始）
    // private String currentStageText;

    // 创建时间
    // private java.time.LocalDateTime createTime;
}
