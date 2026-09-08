package com.kk.stumanager.module.crisis.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置记录入参（时间线上的一条）。
 * executorId 不从前端传——由 Service 从登录态取（谁点的谁负责，前端传的不可信）。
 */
@Data
public class CrisisActionCreate {

    @NotNull(message = "事件ID不能为空")
    @Min(value = 1, message = "事件ID不合法")
    private Long incidentId;

    @NotNull(message = "处置时间不能为空")
    private LocalDateTime actionTime;

    @NotBlank(message = "处置措施不能为空")
    @Size(max = 1000, message = "处置措施最长 1000 个字符")
    private String measure;

    @Size(max = 500, message = "处置效果最长 500 个字符")
    private String effect;
}
