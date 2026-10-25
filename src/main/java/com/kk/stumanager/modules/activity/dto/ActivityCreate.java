package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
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
    /** 业务字段：title */
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 100, message = "活动标题最长 100 字")
    private String title;

    /** 活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它（必填） */
    /** 业务字段：category */
    @NotNull(message = "请选择活动类别")
    @Min(value = 1, message = "活动类别只能为 1~9")
    @Max(value = 9, message = "活动类别只能为 1~9")
    private Integer category;

    /** 活动详情（可空，长文本） */
    /** 业务字段：content */
    private String content;

    /** 活动地点（可空，≤100 字） */
    /** 业务字段：location */
    @Size(max = 100, message = "活动地点最长 100 字")
    private String location;

    /** 活动开始时间（必填，格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：startTime */
    @NotNull(message = "请选择活动开始时间")
    private LocalDateTime startTime;

    /** 活动结束时间（必填，须晚于开始时间） */
    /** 业务字段：endTime */
    @NotNull(message = "请选择活动结束时间")
    private LocalDateTime endTime;

    /** 报名截止时间（必填，须不晚于开始时间） */
    /** 业务字段：signupDeadline */
    @NotNull(message = "请选择报名截止时间")
    private LocalDateTime signupDeadline;

    /** 名额上限（可空，默认 0=不限；≥0） */
    /** 床位容量 */
    @Min(value = 0, message = "名额不能为负数")
    private Integer capacity;

    /** 备注（可空，≤255 字） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;

    /** 主办学院（仅 admin 发布时必填；其他角色可不传——服务端强制填本院，传了也会被忽略，防越权指定） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 所属学年（可空 = 当前学年；格式 2026-2027，且两段年份连续） */
    /** 业务字段：academicYear */
    @Pattern(regexp = "^\\d{4}-\\d{4}$", message = "学年格式应为 2026-2027")
    private String academicYear;

    // ===== 第 60 课：主办组织 + PU + 签到/签退窗口 =====

    /** 主办组织（→org_unit.id；可空 = 学院/校级活动；club_leader 必填，且必须是本人负责的组织） */
    /** 业务字段：orgUnitId */
    private Long orgUnitId;

    /** 兜底 PU 单值（0~20，0.5 步进；活动开放了角色档位时以档位为准，此值仅作兜底） */
    /** 业务字段：puScore */
    private BigDecimal puScore;

    /** 是否需要签退：0否 1是（可空，默认 0；开启后签退成功才计分） */
    /** 业务字段：needCheckout */
    private Integer needCheckout;

    /** 可提前签到分钟（可空，默认 30） */
    /** 业务字段：checkinAdvanceMinutes */
    @Min(value = 0, message = "可提前签到分钟不能为负")
    private Integer checkinAdvanceMinutes;

    /** 可延后签到分钟（可空，默认 30） */
    /** 业务字段：checkinDelayMinutes */
    @Min(value = 0, message = "可延后签到分钟不能为负")
    private Integer checkinDelayMinutes;

    /** 可提前签退分钟（可空，默认 0） */
    /** 业务字段：checkoutAdvanceMinutes */
    @Min(value = 0, message = "可提前签退分钟不能为负")
    private Integer checkoutAdvanceMinutes;

    /** 可延后签退分钟（可空，默认 30） */
    /** 业务字段：checkoutDelayMinutes */
    @Min(value = 0, message = "可延后签退分钟不能为负")
    private Integer checkoutDelayMinutes;
}
