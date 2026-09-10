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

    /** 事件ID（必填；≥1，须存在且本人有数据范围权限，首次添加处置记录会把事件推进为「处置中」） */
    @NotNull(message = "事件ID不能为空")
    @Min(value = 1, message = "事件ID不合法")
    private Long incidentId;

    /** 处置时间（必填；格式 yyyy-MM-dd HH:mm:ss，时间线按此字段正序展示） */
    @NotNull(message = "处置时间不能为空")
    private LocalDateTime actionTime;

    /** 处置措施（必填；最长 1000 个字符） */
    @NotBlank(message = "处置措施不能为空")
    @Size(max = 1000, message = "处置措施最长 1000 个字符")
    private String measure;

    /** 处置效果（可空；最长 500 个字符） */
    @Size(max = 500, message = "处置效果最长 500 个字符")
    private String effect;
}
