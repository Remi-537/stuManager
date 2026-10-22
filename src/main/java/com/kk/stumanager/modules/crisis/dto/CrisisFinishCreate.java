package com.kk.stumanager.modules.crisis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 标记「已处置」入参：写一句处置结论（会拼进事件的最终说明）
 *
 * 单独建 DTO 便于后续扩展处置结果附件等字段，不改接口形状。
 */
@Data
public class CrisisFinishCreate {

    /** 处置结论（必填，最长 500 个字符；会拼进事件的最终说明） */
    /** 业务字段：conclusion */
    @NotBlank(message = "处置结论不能为空")
    @Size(max = 500, message = "处置结论最长 500 个字符")
    private String conclusion;
}
