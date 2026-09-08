package com.kk.stumanager.module.crisis.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件上报入参。
 *
 * 【知识点：为什么没有"草稿"字段】上报即存——DTO 里没有 status，
 * 状态由 Service 写死为"待处置"。**用 DTO 的字段形状表达业务约束**，
 * 比"允许传 status 但 Service 忽略它"更不容易出错。
 */
@Data
public class CrisisIncidentCreate {

    /** 1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他 */
    @NotNull(message = "事件类型不能为空")
    @Min(value = 1, message = "事件类型不合法")
    private Integer incidentType;

    /** 1一般 2较大 3重大 4特别重大 */
    @NotNull(message = "事件等级不能为空")
    @Min(value = 1, message = "事件等级不合法")
    private Integer incidentLevel;

    @NotBlank(message = "事件标题不能为空")
    @Size(max = 100, message = "事件标题最长 100 个字符")
    private String title;

    @NotNull(message = "发生时间不能为空")
    private LocalDateTime occurTime;

    @Size(max = 200, message = "发生地点最长 200 个字符")
    private String location;

    @NotBlank(message = "事件描述不能为空")
    @Size(max = 2000, message = "事件描述最长 2000 个字符")
    private String description;

    /** 主责学生档案ID（可空：无单一主责学生的事件） */
    private Long studentId;

    /** 涉及学生ID列表（逗号分隔，仅展示用） */
    @Size(max = 500, message = "涉及学生列表最长 500 个字符")
    private String involveStudentIds;
}
