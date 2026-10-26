package com.kk.stumanager.modules.aid.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 评审入参（两条业务共用）。
 * level 仅困难认定评审使用（学院审核通过时确定等级），可空。
 */
@Data
public class AidReviewCreate {

    /** 业务类型（必填，取值：difficulty困难认定/aid资助申请，其他值 code=400） */
    /** 业务字段：bizType */
    @NotBlank(message = "业务类型不能为空")
    @Size(max = 20, message = "业务类型最长 20 个字符")
    private String bizType;

    /** 业务对象 ID（必填，取值 ≥1；困难认定申请 ID 或资助申请 ID，须为当前级别待评审状态） */
    /** 业务字段：bizId */
    @NotNull(message = "业务对象不能为空")
    private Long bizId;

    /** 评审级别（必填，取值：1 班级评议 / 2 学院审核 / 3 学院复审；困难认定须与当前阶段匹配；奖助学金申请为单级审核，固定传 1） */
    /** 业务字段：reviewLevel */
    @NotNull(message = "评审级别不能为空")
    @Min(value = 1, message = "评审级别只能为 1~3")
    @Max(value = 3, message = "评审级别只能为 1~3")
    private Integer reviewLevel;

    /** 评审结论（必填，取值：1通过 0不通过） */
    /** 业务字段：result */
    @NotNull(message = "评审结论不能为空")
    @Min(value = 0, message = "评审结论只能为 0 或 1")
    @Max(value = 1, message = "评审结论只能为 0 或 1")
    private Integer result;

    /** 认定等级（可空，仅困难认定且学院审核通过时使用；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难，≤50 字符） */
    /** 业务字段：level */
    @Size(max = 50, message = "认定等级编码最长 50 个字符")
    private String level;

    /** 评审意见（可空，≤500 字符） */
    /** 业务字段：opinion */
    @Size(max = 500, message = "评审意见最长 500 个字符")
    private String opinion;
}
