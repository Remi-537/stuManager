package com.kk.stumanager.module.disc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 违纪事件登记入参。
 *
 * 【知识点①】校验分层（第 3 课知识点，本课再落地一次）：
 *   DTO 注解只校验"格式对不对"（非空、长度、必填）；
 *   "合不合理"（违纪时间不能晚于现在、学生档案存不存在、登记人有没有权限）是业务规则，放 Service。
 *   为什么不能全放 DTO？因为"存在性/权限/时间合理性"需要查库、需要登录态，DTO 注解表达不了。
 *
 * 【知识点②】@Size 的语义：
 *   @Size(max = 1000) 限制的是"字符串长度"；description 是违纪事实，太长要拆行——
 *   数据库列 VARCHAR(1000) 与注解上限一致，两端同守一条契约。
 */
@Data
public class DiscCaseCreate {

    /** 违纪学生档案 ID（必填，取值 ≥1，指向 stu_student.id） */
    @NotNull(message = "违纪学生不能为空")
    private Long studentId;

    /** 违纪发生时间（必填，ISO-8601，如 2026-09-01T14:30:00；不能晚于当前时间——Service 校验，否则 code=400） */
    @NotNull(message = "违纪发生时间不能为空")
    private LocalDateTime occurTime;

    /** 违纪地点（可空，≤100 字符） */
    @Size(max = 100, message = "违纪地点最长 100 个字符")
    private String location;

    /** 违纪事实描述（必填，≤1000 字符） */
    @NotBlank(message = "违纪事实描述不能为空")
    @Size(max = 1000, message = "违纪事实描述最长 1000 个字符")
    private String description;
}
