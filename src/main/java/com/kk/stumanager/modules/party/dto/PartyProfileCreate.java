package com.kk.stumanager.modules.party.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 党团档案建档入参
 *
 * 建档对象由 personType 区分：2 学生（必填 studentId，忽略 userId）、1 教师（必填 userId，忽略 studentId）。
 *
 * profileType 可空（null 时 Service 默认 3 团员）——建档场景多为新入学的团员，默认值替用户少填一项。
 * 第 49 课：profileType 只允许 1入党流程 / 3团员；2预备党员已废弃（身份由流程阶段推导，传 2 → 400）。
 */
@Data
public class PartyProfileCreate {

    /** 人员类型：1教师 2学生（可空，默认 2 学生） */
    /** 业务字段：personType */
    @Min(value = 1, message = "人员类型只能为 1~2")
    @Max(value = 2, message = "人员类型只能为 1~2")
    private Integer personType;

    /** 学生档案ID（personType=2 时必填，=1 时忽略） */
    /** 学生档案ID */
    private Long studentId;

    /** 教师登录账号ID（personType=1 时必填，=2 时忽略） */
    /** 业务字段：userId */
    private Long userId;

    /** 档案类型：1入党流程 3团员（可空，默认 3 团员；2预备党员已废弃禁止传入） */
    /** 业务字段：profileType */
    @Min(value = 1, message = "档案类型只能为 1 或 3")
    @Max(value = 3, message = "档案类型只能为 1 或 3")
    private Integer profileType;

    /** 所在支部名称（可空；最长 100 个字符） */
    /** 业务字段：branchName */
    @Size(max = 100, message = "支部名称最长 100 个字符")
    private String branchName;

    /** 入团/入党日期（可空；格式 yyyy-MM-dd） */
    /** 业务字段：joinDate */
    private java.time.LocalDate joinDate;

    /** 备注（可空；最长 500 个字符） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;

    /**
     * 当前阶段：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正
     * 6正式党员（可空，默认 1，补录可指定；学生/教师入党流程档案均生效）
     */
    /** 业务字段：currentStage */
    @Min(value = 1, message = "阶段只能为 1~6")
    @Max(value = 6, message = "阶段只能为 1~6")
    private Integer currentStage;
}
