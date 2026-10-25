package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 学生报名入参。 */
@Data
public class AwardApplicationCreate {

    @NotNull(message = "请选择要申报的奖项")
    private Long itemId;

    @Size(max = 1000, message = "申请理由最长 1000 字")
    private String applyReason;
}
