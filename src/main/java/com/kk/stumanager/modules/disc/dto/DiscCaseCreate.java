package com.kk.stumanager.modules.disc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 违纪事件登记入参。
 *
 * 字段注解只校验格式（非空、长度）；违纪时间不能晚于当前时间、学生档案是否存在、登记人权限由 Service 校验。
 */
@Data
public class DiscCaseCreate {

    /** 违纪学生档案 ID（必填，取值 ≥1） */
    /** 学生档案ID */
    @NotNull(message = "违纪学生不能为空")
    private Long studentId;

    /** 违纪发生时间（必填，ISO-8601，不能晚于当前时间） */
    /** 业务字段：occurTime */
    @NotNull(message = "违纪发生时间不能为空")
    private LocalDateTime occurTime;

    /** 违纪地点（可空，≤100 字符） */
    /** 业务字段：location */
    @Size(max = 100, message = "违纪地点最长 100 个字符")
    private String location;

    /** 违纪事实描述（必填，≤1000 字符） */
    /** 业务字段：description */
    @NotBlank(message = "违纪事实描述不能为空")
    @Size(max = 1000, message = "违纪事实描述最长 1000 个字符")
    private String description;
}
