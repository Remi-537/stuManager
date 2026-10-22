package com.kk.stumanager.modules.assess.dto;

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

    /** 测评方案ID（必填；须为启用中且处于打分窗口期内的方案） */
    /** 业务字段：schemeId */
    @NotNull(message = "方案不能为空")
    private Long schemeId;

    /** 学生档案ID（必填；须在评分人数据范围内，学生自评时须为本人） */
    /** 学生档案ID */
    @NotNull(message = "学生不能为空")
    private Long studentId;

    /** 叶子指标ID（必填；须属于该方案且为二级叶子指标） */
    /** 业务字段：indicatorId */
    @NotNull(message = "指标不能为空")
    private Long indicatorId;

    /** 评分人类型：1自评 2班评 3辅导员评（必填；学生只能 1，辅导员 2/3） */
    /** 业务字段：scorerType */
    @NotNull(message = "评分人类型不能为空")
    @Min(value = 1, message = "评分人类型只能为 1~3")
    @Max(value = 3, message = "评分人类型只能为 1~3")
    private Integer scorerType;

    /** 分值（必填；≥0，不得超过该指标满分） */
    /** 业务字段：score */
    @NotNull(message = "分值不能为空")
    @DecimalMin(value = "0", message = "分值不能为负数")
    private BigDecimal score;

    /** 评分备注（可空；最长 500 个字符） */
    /** 备注 */
    @Size(max = 500, message = "评分备注最长 500 个字符")
    private String remark;
}
