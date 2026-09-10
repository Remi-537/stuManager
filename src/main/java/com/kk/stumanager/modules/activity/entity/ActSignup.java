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

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;
}
