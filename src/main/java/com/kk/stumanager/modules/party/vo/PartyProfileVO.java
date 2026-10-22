package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 党团档案响应模型
 *
 * 用于 GET /party/profile/page 分页列表项与流程详情头部。
 *
 * 联表字段：studentName / className 联表带出；personName 取学生学籍姓名或教师账号姓名；
 * currentStage 取进行中/待审的流程阶段。personTypeText / profileTypeText / currentStageText 由 Service 用枚举翻译。
 * 第 49 课：列表"身份"列改用 derivedIdentityText（流程推导，单一事实源），stageProgressText 给材料进度小尾巴。
 */
@Data
public class PartyProfileVO {

    /** 档案ID */
    /** 记录ID */
    private Long id;

    /** 学生档案ID；教师档案为 null */
    /** 学生档案ID */
    private Long studentId;

    /** 人员类型：1教师 2学生 */
    /** 业务字段：personType */
    private Integer personType;

    /** 人员类型文案（教师/学生）；未回填时为 null */
    /** 业务字段：personTypeText */
    private String personTypeText;

    /** 姓名：学生取学籍姓名、教师取账号姓名；联表带出，未关联时为 null */
    /** 业务字段：personName */
    private String personName;

    /** 学生姓名（保留兼容字段）；教师档案时为 null */
    /** 学生姓名 */
    private String studentName;

    /** 学号（sys_user.user_no 主权，经 stu_student.user_id 联出）；教师档案或未绑账号时为 null */
    /** 学号 */
    private String studentNo;

    /** 班级名称；联表带出，教师档案或学生未分班时为 null */
    /** 班级名称 */
    private String className;

    /** 档案类型：1入党流程 3团员（2预备党员已废弃，仅存量数据出现） */
    /** 业务字段：profileType */
    private Integer profileType;

    /** 档案类型文案（入党流程/团员）；未回填时为 null */
    /** 业务字段：profileTypeText */
    private String profileTypeText;

    /** 所在支部名称，如「计算机学院学生第一党支部」（可空） */
    /** 业务字段：branchName */
    private String branchName;

    /** 入团/入党日期（yyyy-MM-dd，可空） */
    /** 业务字段：joinDate */
    private LocalDate joinDate;

    /** 备注（可空） */
    /** 备注 */
    private String remark;

    /** 当前阶段：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正 6正式党员；无进行中/待审阶段时为 null */
    /** 业务字段：currentStage */
    private Integer currentStage;

    /** 当前阶段文案（取值同 currentStage）；无进行中/待审阶段时为 null */
    /** 业务字段：currentStageText */
    private String currentStageText;

    /** 当前进行中/待审阶段的状态：0进行中 1已提交待审；无进行中阶段时为 null */
    /** 业务字段：currentStageStatus */
    private Integer currentStageStatus;

    /** 入党流程档案是否已推到终态（正式党员）；团员/教师档案与未完成流程为 false */
    /** 业务字段：finished */
    private boolean finished;

    /** 推导身份码：1入党申请人 2入党积极分子 3发展对象 4发展对象（接收审批中） 5预备党员 6正式党员 7团员 */
    /** 业务字段：derivedIdentity */
    private Integer derivedIdentity;

    /** 推导身份文案（列表"身份"列显示用；未推导时为 null） */
    /** 业务字段：derivedIdentityText */
    private String derivedIdentityText;

    /** 当前阶段材料进度，如「已传3/应传9·待审2」；团员/教师档案或已毕业为 null */
    /** 业务字段：stageProgressText */
    private String stageProgressText;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
