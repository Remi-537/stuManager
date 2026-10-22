package com.kk.stumanager.modules.disc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交申诉入参。
 *
 * 申诉对象只能是本人已生效的处分决定，身份与状态由 Service 校验。
 */
@Data
public class DiscAppealCreate {

    /** 被申诉的处分决定 ID（必填，须为本人已生效的处分决定） */
    /** 业务字段：decisionId */
    @NotNull(message = "被申诉的处分决定不能为空")
    private Long decisionId;

    /** 申诉理由（必填，≤1000 字符） */
    /** 失败原因 */
    @NotBlank(message = "申诉理由不能为空")
    @Size(max = 1000, message = "申诉理由最长 1000 个字符")
    private String reason;
}
