package com.kk.stumanager.module.party.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// ============================================================
// 第 17 课 · 建档入参
// 【知识点】profileType 可空（null → Service 默认 3 团员）：
//   建档场景多是"新入学的团员"，让默认值替用户少填一项。
// ============================================================
import lombok.Data;

@Data
public class PartyProfileCreate {

    // 人员类型：1教师 2学生（不传默认 2 学生）
    @Min(value = 1, message = "人员类型只能为 1~2")
    @Max(value = 2, message = "人员类型只能为 1~2")
    private Integer personType;

    // 学生档案ID（personType=2 时必填）
    private Long studentId;

    // 教师登录账号ID（personType=1 时必填）
    private Long userId;

    // 档案身份：1党员 2预备党员 3团员（可空，Service 默认 3）
    @Min(value = 1, message = "档案身份只能为 1~3")
    @Max(value = 3, message = "档案身份只能为 1~3")
    private Integer profileType;

    // 所在支部（可空）
    @Size(max = 100, message = "支部名称最长 100 个字符")
    private String branchName;

    // 入团/入党日期（可空，LocalDate）
    private java.time.LocalDate joinDate;

    // 备注
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;

    // 建档时的当前阶段（1~5，可空 → 默认 1 入党申请人）
    // 【第 29 课整改】历史档案补录时可能已经处于"积极分子/发展对象"等阶段，
    // 建档时必须允许直接指定，否则"档案身份与当前阶段不匹配"。
    @Min(value = 1, message = "阶段只能为 1~5")
    @Max(value = 5, message = "阶段只能为 1~5")
    private Integer currentStage;
}
