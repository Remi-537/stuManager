package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动响应模型
 *
 * 列表页展示 + 详情页展示共用：列表不需要的字段（content）也会返回，前端自行取用。
 */
@Data
public class ActivityVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;

    /** 活动标题 */
    /** 业务字段：title */
    private String title;

    /** 活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它 */
    /** 业务字段：category */
    private Integer category;

    /** 活动类别文案（枚举翻译，如"文体艺术"） */
    /** 业务字段：categoryText */
    private String categoryText;

    /** 活动详情（长文本） */
    /** 业务字段：content */
    private String content;

    /** 活动地点 */
    /** 业务字段：location */
    private String location;

    /** 活动开始时间。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：startTime */
    private LocalDateTime startTime;

    /** 活动结束时间。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：endTime */
    private LocalDateTime endTime;

    /** 报名截止时间。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：signupDeadline */
    private LocalDateTime signupDeadline;

    /** 名额上限，0=不限 */
    /** 床位容量 */
    private Integer capacity;

    /** 已报名人数（冗余计数） */
    /** 业务字段：signupCount */
    private Integer signupCount;

    /** 状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（枚举翻译，如"报名中"） */
    /** 状态文案 */
    private String statusText;

    /** 所属学年（如 2026-2027；决定本活动 PU 的学年归属） */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 发布人用户 ID */
    /** 业务字段：publisherId */
    private Long publisherId;

    /** 发布人姓名。联表带出，未关联时为 null */
    /** 业务字段：publisherName */
    private String publisherName;

    /** 主办学院 ID（第43课院级收口：非 admin 列表/详情恒为本学院） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 主办学院名称（联表 edu_college 带出，未关联时为 null） */
    /** 学院名称 */
    private String collegeName;

    /** 备注 */
    /** 备注 */
    private String remark;

    /** 创建时间。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 当前登录学生是否已报名（仅学生视角/详情接口填充，管理视角为 null） */
    /** 业务字段：signedUp */
    private Boolean signedUp;

    /** 当前登录学生的报名状态：1已报名 2已取消 3已签到（未报名为 null） */
    /** 业务字段：mySignupStatus */
    private Integer mySignupStatus;

    // ===== 第 60 课：主办组织 + PU + 签到/签退窗口 =====

    /** 主办组织 ID（NULL=学院/校级活动）；与评奖的"组织经历"口径打通 */
    /** 业务字段：orgUnitId */
    private Long orgUnitId;

    /** 兜底 PU 单值（0=不计分；活动开放角色档位时以档位为准） */
    /** 业务字段：puScore */
    private java.math.BigDecimal puScore;

    /** 是否需要签退：0否 1是（开启后签退成功才计分） */
    /** 业务字段：needCheckout */
    private Integer needCheckout;

    /** 签到/签退窗口（分钟）：以 start_time / end_time 为锚点 */
    /** 可提前签到分钟 */
    /** 业务字段：checkinAdvanceMinutes */
    private Integer checkinAdvanceMinutes;
    /** 可延后签到分钟 */
    /** 业务字段：checkinDelayMinutes */
    private Integer checkinDelayMinutes;
    /** 可提前签退分钟 */
    /** 业务字段：checkoutAdvanceMinutes */
    private Integer checkoutAdvanceMinutes;
    /** 可延后签退分钟（相对 end_time） */
    /** 业务字段：checkoutDelayMinutes */
    private Integer checkoutDelayMinutes;
}
