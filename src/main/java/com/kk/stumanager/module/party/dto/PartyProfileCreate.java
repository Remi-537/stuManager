package com.kk.stumanager.module.party.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 党团档案建档入参
 *
 * 建档对象由 personType 区分：2 学生（必填 studentId，忽略 userId）、1 教师（必填 userId，忽略 studentId）。
 *
 * profileType 可空（null 时 Service 默认 3 团员）——建档场景多为新入学的团员，默认值替用户少填一项。
 */
@Data
public class PartyProfileCreate {

    /** 人员类型：1教师 2学生（可空，默认 2 学生） */
    @Min(value = 1, message = "人员类型只能为 1~2")
    @Max(value = 2, message = "人员类型只能为 1~2")
    private Integer personType;

    /** 学生档案ID（personType=2 时必填，=1 时忽略） */
    private Long studentId;

    /** 教师登录账号ID（personType=1 时必填，=2 时忽略） */
    private Long userId;

    /** 档案身份：1党员 2预备党员 3团员（可空，默认 3 团员） */
    @Min(value = 1, message = "档案身份只能为 1~3")
    @Max(value = 3, message = "档案身份只能为 1~3")
    private Integer profileType;

    /** 所在支部名称（可空；最长 100 个字符） */
    @Size(max = 100, message = "支部名称最长 100 个字符")
    private String branchName;

    /** 入团/入党日期（可空；格式 yyyy-MM-dd） */
    private java.time.LocalDate joinDate;

    /** 备注（可空；最长 500 个字符） */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;

    /**
     * 当前阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员（可空，默认 1，补录可指定）
     */
    @Min(value = 1, message = "阶段只能为 1~5")
    @Max(value = 5, message = "阶段只能为 1~5")
    private Integer currentStage;
}
