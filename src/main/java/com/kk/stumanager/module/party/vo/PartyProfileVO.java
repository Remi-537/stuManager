package com.kk.stumanager.module.party.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 党团档案响应模型
 *
 * <p>用于 GET /party/profile/page 分页列表项（PageResult.records 的元素）。</p>
 *
 * <p>联表字段：studentName / className 由 XML LEFT JOIN stu_student、edu_class 带出；
 * personName 由 COALESCE(stu_student.name, sys_user.real_name) 带出（学生取学籍姓名、教师取账号姓名）；
 * currentStage 由 LEFT JOIN「进行中」（stage_status=0）的 party_process 行带出。
 * 文案字段 personTypeText / profileTypeText / currentStageText 由 Service 用枚举/常量翻译。</p>
 *
 * <p>第 17 课知识点（档案出参 VO）：实体字段 + 联表字段 + 枚举文案字段三合一，
 * 前端表格直接渲染，不再逐行回查字典。</p>
 */
@Data
public class PartyProfileVO {

    /** 档案主键；数据来源：party_profile.id；非空 */
    private Long id;

    /** 学生档案ID（→stu_student.id）；数据来源：party_profile.student_id；教师档案为 null（第 29 课整改 18 起支持教师档案） */
    private Long studentId;

    /** 人员类型：1教师 2学生；数据来源：party_profile.person_type；建档时默认 2，非空 */
    private Integer personType;

    /** 人员类型文案（教师/学生）；数据来源：Service 按 personType 翻译（值为 1 时「教师」，其余含 null 一律「学生」）；该字段本身由 Service 回填，未回填时为 null */
    private String personTypeText;

    /** 姓名；数据来源：XML COALESCE(stu_student.name, sys_user.real_name)——学生取学籍姓名、教师取登录账号姓名；学生与账号都未关联成功时为 null */
    private String personName;

    /** 学生姓名（保留兼容字段）；数据来源：XML JOIN stu_student.name；教师档案（student_id 为 null）时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经学生所在班级）；教师档案或学生未分班时为 null */
    private String className;

    /** 档案身份码：1党员 2预备党员 3团员（PartyProfileType 枚举）；数据来源：party_profile.profile_type；非空（Service 建档默认 3团员） */
    private Integer profileType;

    /** 档案身份文案（党员/预备党员/团员）；数据来源：Service 用 PartyProfileType.of(code).getText() 翻译；该字段由 Service 回填，未回填时为 null */
    private String profileTypeText;

    /** 所在支部名称，如「计算机学院学生第一党支部」；数据来源：party_profile.branch_name；可空（建档未填时为 null） */
    private String branchName;

    /** 入团/入党日期；格式 yyyy-MM-dd（LocalDate）；数据来源：party_profile.join_date；可空 */
    private LocalDate joinDate;

    /** 备注；数据来源：party_profile.remark；可空 */
    private String remark;

    /** 当前所处阶段码：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员（PartyStage 枚举）；数据来源：LEFT JOIN party_process 中 stage_status=0（进行中）的那一行 stage；null = 无进行中流程行（教师档案恒为 null，或流程未开始/已全部完成） */
    private Integer currentStage;

    /** 当前阶段文案（入党申请人/积极分子/发展对象/预备党员/正式党员）；数据来源：Service 仅当 currentStage 非 null 时用 PartyStage.of(code).getText() 翻译；currentStage 为 null 时该字段为 null */
    private String currentStageText;

    /** 创建时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：party_profile.create_time；非空 */
    private LocalDateTime createTime;
}
