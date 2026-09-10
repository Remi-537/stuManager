package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 党团档案响应模型
 *
 * 用于 GET /party/profile/page 分页列表项。
 *
 * 联表字段：studentName / className 联表带出；personName 取学生学籍姓名或教师账号姓名；
 * currentStage 取进行中流程的阶段。文案字段 personTypeText / profileTypeText / currentStageText 由 Service 用枚举翻译。
 */
@Data
public class PartyProfileVO {

    /** 档案ID */
    private Long id;

    /** 学生档案ID；教师档案为 null */
    private Long studentId;

    /** 人员类型：1教师 2学生 */
    private Integer personType;

    /** 人员类型文案（教师/学生）；未回填时为 null */
    private String personTypeText;

    /** 姓名：学生取学籍姓名、教师取账号姓名；联表带出，未关联时为 null */
    private String personName;

    /** 学生姓名（保留兼容字段）；教师档案时为 null */
    private String studentName;

    /** 班级名称；联表带出，教师档案或学生未分班时为 null */
    private String className;

    /** 档案身份：1党员 2预备党员 3团员 */
    private Integer profileType;

    /** 档案身份文案（党员/预备党员/团员）；未回填时为 null */
    private String profileTypeText;

    /** 所在支部名称，如「计算机学院学生第一党支部」（可空） */
    private String branchName;

    /** 入团/入党日期（yyyy-MM-dd，可空） */
    private LocalDate joinDate;

    /** 备注（可空） */
    private String remark;

    /** 当前阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员；无进行中流程行时为 null */
    private Integer currentStage;

    /** 当前阶段文案（取值同 currentStage）；无进行中流程行时为 null */
    private String currentStageText;

    /** 创建时间 */
    private LocalDateTime createTime;
}
