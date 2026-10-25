package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动实体
 *
 * 对应表：act_activity。一条记录 = 一场活动，状态由 ActActivityStatus 状态机推进。
 */
@Data
public class ActActivity {

    /** 主键 */
    private Long id;

    /** 活动标题 */
    private String title;

    /** 活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它 */
    private Integer category;

    /** 活动详情（长文本，前端富文本或纯文本展示） */
    private String content;

    /** 活动地点 */
    private String location;

    /** 活动开始时间 */
    private LocalDateTime startTime;

    /** 活动结束时间 */
    private LocalDateTime endTime;

    /** 报名截止时间（必须早于开始时间） */
    private LocalDateTime signupDeadline;

    /** 名额上限，0=不限 */
    private Integer capacity;

    /** 已报名人数（冗余计数，报名/取消时在同一事务里维护） */
    private Integer signupCount;

    /** 状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消 */
    private Integer status;

    /** 主办学院（第43课院级收口）：取发布者学院，非 admin 只能维护/参与本院活动 */
    private Long collegeId;

    /** 发布人（sys_user.id） */
    private Long publisherId;

    /** 所属学年（如 2026-2027；发布时选择，默认当前学年；决定本活动 PU 的学年归属） */
    private String academicYear;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间（每次修改自动刷新） */
    private LocalDateTime updateTime;

    // ===== 第 60 课：主办组织 + PU + 签到/签退窗口 =====

    /** 主办组织（→org_unit.id；NULL=学院/校级活动） */
    private Long orgUnitId;

    /** 兜底 PU 单值（未启用角色档位时使用；0=不计分） */
    private java.math.BigDecimal puScore;

    /** 是否需要签退：0否 1是（开签退的活动签退成功才计分） */
    private Integer needCheckout;

    /** 可提前签到分钟（相对 start_time） */
    private Integer checkinAdvanceMinutes;
    /** 可延后签到分钟（相对 start_time） */
    private Integer checkinDelayMinutes;
    /** 可提前签退分钟（相对 end_time） */
    private Integer checkoutAdvanceMinutes;
    /** 可延后签退分钟（相对 end_time） */
    private Integer checkoutDelayMinutes;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
