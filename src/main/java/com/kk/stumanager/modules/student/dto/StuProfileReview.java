package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 辅导员审核个人信息变更。 */
@Data
public class StuProfileReview {
    /** 审核结果：1通过、2驳回 */
    @Min(value = 1, message = "审核结论只能为通过或驳回")
    @Max(value = 2, message = "审核结论只能为通过或驳回")
    private Integer decision;
    /** 备注 */
    @Size(max = 255, message = "审核意见最长 255 个字符")
    private String remark;
}
