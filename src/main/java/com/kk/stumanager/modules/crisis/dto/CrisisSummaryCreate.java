package com.kk.stumanager.modules.crisis.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 总结复盘入参（四段式：原因 / 经过 / 教训 / 改进）
 *
 * 提交总结会把事件推进到终态「已复盘」；同一事件重复提交为覆盖修改。
 */
@Data
public class CrisisSummaryCreate {

    /** 事件ID（必填，≥1；须为「已处置」状态；同一事件重复提交=覆盖） */
    /** 业务字段：incidentId */
    @NotNull(message = "事件ID不能为空")
    @Min(value = 1, message = "事件ID不合法")
    private Long incidentId;

    /** 原因分析（可空，最长 2000 个字符） */
    /** 业务字段：causeAnalysis */
    @Size(max = 2000, message = "原因分析最长 2000 个字符")
    private String causeAnalysis;

    /** 处置经过（可空，最长 2000 个字符） */
    /** 业务字段：handlingProcess */
    @Size(max = 2000, message = "处置经过最长 2000 个字符")
    private String handlingProcess;

    /** 经验教训（可空，最长 2000 个字符） */
    /** 业务字段：lesson */
    @Size(max = 2000, message = "经验教训最长 2000 个字符")
    private String lesson;

    /** 改进措施（可空，最长 2000 个字符） */
    /** 业务字段：improvement */
    @Size(max = 2000, message = "改进措施最长 2000 个字符")
    private String improvement;
}
