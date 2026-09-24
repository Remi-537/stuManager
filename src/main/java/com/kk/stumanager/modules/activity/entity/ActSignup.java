package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动报名实体
 *
 * 对应表：act_signup。一条记录 = 一个学生在一场活动上的一次报名（唯一键 activity_id + student_id）。
 */
@Data
public class ActSignup {

    /** 主键 */
    private Long id;

    /** 活动 ID */
    private Long activityId;

    /** 学生档案 ID（stu_student.id，不是登录账号 sys_user.id） */
    private Long studentId;

    /** 状态：1已报名 2已取消 3已签到 */
    private Integer status;

    /** 备注（如取消原因） */
    private String remark;

    /** 报名时间 */
    private LocalDateTime signupTime;

    /** 取消时间（未取消为 null） */
    private LocalDateTime cancelTime;

    /** 报名时选择的 PU 角色档位（→act_pu_role.id；第 60 课起报名必选） */
    private Long puRoleId;

    /** 签到时间 / 方式（1扫码 2教师补签） */
    private LocalDateTime checkinTime;
    private Integer checkinType;

    /** 签退时间 / 方式（需签退的活动：签退成功才产生 PU 待发放） */
    private LocalDateTime checkoutTime;
    private Integer checkoutType;

    /** 计分快照（按所选档位定格；NULL=未计分） */
    private java.math.BigDecimal puScore;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
