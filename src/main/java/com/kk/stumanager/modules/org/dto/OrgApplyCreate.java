package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交组织成立/解散申请入参
 *
 * 归属学院由服务端从申请人学生档案推导（档案→班级→学院），前端不传；
 * 成立必填 unitType/unitName；解散必填 targetUnitId 且申请人须为该组织正职。
 */
@Data
public class OrgApplyCreate {

    /** 申请类型：1成立 2解散（必填） */
    /** 业务字段：applyType */
    @NotNull(message = "请选择申请类型")
    @Min(value = 1, message = "申请类型只能为 1~2")
    @Max(value = 2, message = "申请类型只能为 1~2")
    private Integer applyType;

    /** 解散时必填：要解散的组织 ID（须为申请人任正职的组织） */
    /** 业务字段：targetUnitId */
    private Long targetUnitId;

    /** 成立时必填：1社团 2学生会 */
    /** 业务字段：unitType */
    @Min(value = 1, message = "组织类型只能为 1~3")
    @Max(value = 3, message = "组织类型只能为 1~3")
    private Integer unitType;

    /** 成立时必填：组织名称（≤100 字） */
    /** 业务字段：unitName */
    @Size(max = 100, message = "组织名称最长 100 字")
    private String unitName;

    /** 成立"部门"时必填：所属学生会 ID（可空=申请顶层组织） */
    /** 业务字段：parentId */
    private Long parentId;

    /** 指导老师（可空，≤50 字） */
    /** 业务字段：advisor */
    @Size(max = 50, message = "指导老师最长 50 字")
    private String advisor;

    /** 申请理由（必填，≤500 字） */
    /** 失败原因 */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 500, message = "申请理由最长 500 字")
    private String reason;
}
