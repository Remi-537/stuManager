package com.kk.stumanager.module.crisis.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 总结复盘入参（四段式：原因 / 经过 / 教训 / 改进）。
 * 提交总结会把事件推进到终态"已复盘"；同一事件重复提交 = 覆盖修改（upsert）。
 */
@Data
public class CrisisSummaryCreate {

    @NotNull(message = "事件ID不能为空")
    @Min(value = 1, message = "事件ID不合法")
    private Long incidentId;

    @Size(max = 2000, message = "原因分析最长 2000 个字符")
    private String causeAnalysis;

    @Size(max = 2000, message = "处置经过最长 2000 个字符")
    private String handlingProcess;

    @Size(max = 2000, message = "经验教训最长 2000 个字符")
    private String lesson;

    @Size(max = 2000, message = "改进措施最长 2000 个字符")
    private String improvement;
}
