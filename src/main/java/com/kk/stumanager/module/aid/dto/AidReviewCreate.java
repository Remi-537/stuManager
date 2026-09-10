package com.kk.stumanager.module.aid.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 评审入参（两条业务共用）。
 * level 只有困难认定评审用（学院通过时确定等级）——做成可空，Service 按 bizType 决定用不用。
 */
@Data
public class AidReviewCreate {

    /** 业务类型（必填，取值：difficulty困难认定 / aid资助申请，其他值 code=400，≤20 字符） */
    @NotBlank(message = "业务类型不能为空")
    @Size(max = 20, message = "业务类型最长 20 个字符")
    private String bizType;

    /** 业务对象 ID（必填，取值 ≥1；困难认定申请 ID 或资助申请 ID，须为当前级别待评审状态） */
    @NotNull(message = "业务对象不能为空")
    private Long bizId;

    /** 评审级别（必填，取值：1班级评议 2学院审核 3学校审定；须与登录角色匹配，否则 code=403） */
    @NotNull(message = "评审级别不能为空")
    @Min(value = 1, message = "评审级别只能为 1~3")
    @Max(value = 3, message = "评审级别只能为 1~3")
    private Integer reviewLevel;

    /** 评审结论（必填，取值：1通过 / 0不通过） */
    @NotNull(message = "评审结论不能为空")
    @Min(value = 0, message = "评审结论只能为 0 或 1")
    @Max(value = 1, message = "评审结论只能为 0 或 1")
    private Integer result;

    /** 认定等级（可空，仅 bizType=difficulty 且学院审核通过时使用；字典 difficulty_level：special特别困难 / comparative比较困难 / general一般困难，≤50 字符） */
    @Size(max = 50, message = "认定等级编码最长 50 个字符")
    private String level;

    /** 评审意见（可空，≤500 字符） */
    @Size(max = 500, message = "评审意见最长 500 个字符")
    private String opinion;
}
