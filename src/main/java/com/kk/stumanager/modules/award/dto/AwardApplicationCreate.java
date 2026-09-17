package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 申请/推荐入参
 *
 * studentId 由前端传，但必须复核范围：学生自荐时须等于登录人绑定档案（否则是越权代申请），
 * 辅导员推荐时须是本人带班学生。
 */
@Data
public class AwardApplicationCreate {

    /** 奖项ID（必填，≥1；须为申报中的奖项且当前在申报期内） */
    @NotNull(message = "奖项ID不能为空")
    @Min(value = 1, message = "奖项ID不合法")
    private Long itemId;

    /** 学生档案ID（学生自荐时可空，由登录态推导；辅导员推荐时必填且须为本人带班学生） */
    @Min(value = 1, message = "学生ID不合法")
    private Long studentId;

    /** 申请方式（必填）：1自荐 2辅导员推荐（只有两档，补 @Max 防 3+ 脏码入库/走错分支） */
    @NotNull(message = "申请方式不能为空")
    @Min(value = 1, message = "申请方式不合法")
    @Max(value = 2, message = "申请方式不合法")
    private Integer applyType;

    /** 申请理由（必填，最长 1000 个字符） */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 1000, message = "申请理由最长 1000 个字符")
    private String reason;

    /** 证明材料说明（可空；附件清单或路径，最长 500 个字符） */
    @Size(max = 500, message = "证明材料说明最长 500 个字符")
    private String materials;
}
