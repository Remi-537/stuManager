package com.kk.stumanager.module.assess.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 打分入参（逐条提交：一个学生×一个叶子指标×一个评分人类型 = 一行）。
 * 重评走 upsert（唯一键判重改分）；窗口期/数据范围/指标属于方案 等校验在 Service。
 */
@Data
public class AssessRecordCreate {

    @NotNull(message = "方案不能为空")
    private Long schemeId;

    @NotNull(message = "学生不能为空")
    private Long studentId;

    @NotNull(message = "指标不能为空")
    private Long indicatorId;

    /** 评分人类型：1自评 2班评 3辅导员评（student 只能 1；counselor 2/3；由 Service 按角色校验） */
    @NotNull(message = "评分人类型不能为空")
    @Min(value = 1, message = "评分人类型只能为 1~3")
    @Max(value = 3, message = "评分人类型只能为 1~3")
    private Integer scorerType;

    @NotNull(message = "分值不能为空")
    @DecimalMin(value = "0", message = "分值不能为负数")
    private BigDecimal score;

    @Size(max = 500, message = "评分备注最长 500 个字符")
    private String remark;
}
