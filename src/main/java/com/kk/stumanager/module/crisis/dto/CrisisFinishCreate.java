package com.kk.stumanager.module.crisis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 标记"已处置"入参：写一句处置结论（会拼进事件的最终说明）。
 * 单独建 DTO 而不是用 @RequestParam，是为了将来加"处置结果附件/满意度"等字段时不改接口形状。
 */
@Data
public class CrisisFinishCreate {

    /** 处置结论（必填；最长 500 个字符，会拼进事件的最终说明） */
    @NotBlank(message = "处置结论不能为空")
    @Size(max = 500, message = "处置结论最长 500 个字符")
    private String conclusion;
}
