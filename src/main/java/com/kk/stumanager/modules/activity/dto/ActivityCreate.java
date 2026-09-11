package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动创建/编辑入参
 *
 * 时间三兄弟的先后关系（Service 里做跨字段校验，注解表达不了"字段之间"的规则）：
 * 报名截止时间 ≤ 活动开始时间，且活动开始时间早于活动结束时间。
 */
@Data
public class ActivityCreate {

    /** 活动标题（必填，≤100 字） */
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 100, message = "活动标题最长 100 字")
    private String title;

    /** 活动类别：1文体 2学术 3志愿 4社团 5其他（必填） */
    @NotNull(message = "请选择活动类别")
    @Min(value = 1, message = "活动类别只能为 1~5")
    @Max(value = 5, message = "活动类别只能为 1~5")
    private Integer category;

    /** 活动详情（可空，长文本） */
    private String content;

    /** 活动地点（可空，≤100 字） */
    @Size(max = 100, message = "活动地点最长 100 字")
    private String location;

    /** 活动开始时间（必填，格式 yyyy-MM-dd HH:mm:ss） */
    @NotNull(message = "请选择活动开始时间")
    private LocalDateTime startTime;

    /** 活动结束时间（必填，须晚于开始时间） */
    @NotNull(message = "请选择活动结束时间")
    private LocalDateTime endTime;

    /** 报名截止时间（必填，须不晚于开始时间） */
    @NotNull(message = "请选择报名截止时间")
    private LocalDateTime signupDeadline;

    /** 名额上限（可空，默认 0=不限；≥0） */
    @Min(value = 0, message = "名额不能为负数")
    private Integer capacity;

    /** 备注（可空，≤255 字） */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;

    /** 主办学院（仅 admin 发布时必填；其他角色可不传——服务端强制填本院，传了也会被忽略，防越权指定） */
    private Long collegeId;
}
