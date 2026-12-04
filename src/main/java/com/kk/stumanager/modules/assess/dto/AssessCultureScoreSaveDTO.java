package com.kk.stumanager.modules.assess.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

/** 按学生与学年录入最终 B 维度成绩，不录入课程明细。 */
@Data
public class AssessCultureScoreSaveDTO {
    @NotNull(message = "请选择学生")
    @Positive(message = "学生标识无效")
    private Long studentId;

    @NotBlank(message = "请选择具体学年")
    private String academicYear;

    @NotNull(message = "请填写 B 维度成绩")
    @DecimalMin(value = "0", message = "B 维度成绩不能为负数")
    @Digits(integer = 8, fraction = 2, message = "B 维度成绩最多八位整数、两位小数")
    private BigDecimal score;
}
