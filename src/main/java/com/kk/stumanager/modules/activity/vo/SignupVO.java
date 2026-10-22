package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名名单响应模型
 *
 * 管理端看名单用：一行 = 一个学生的报名记录（含学号/姓名/班级，便于导出与现场点名）。
 */
@Data
public class SignupVO {

    /** 报名记录 ID */
    /** 记录ID */
    private Long id;

    /** 活动 ID */
    /** 业务字段：activityId */
    private Long activityId;

    /** 学生档案 ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名。联表带出（stu_student.name），未关联时为 null */
    /** 学生姓名 */
    private String studentName;

    /** 学号。联表带出（sys_user.user_no），未关联时为 null */
    /** 学号 */
    private String studentNo;

    /** 班级名称。联表带出（edu_class.class_name），未分班时为 null */
    /** 班级名称 */
    private String className;

    /** 状态：1已报名 2已取消 3已签到 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（枚举翻译，如"已报名"） */
    /** 状态文案 */
    private String statusText;

    /** 报名时间。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：signupTime */
    private LocalDateTime signupTime;

    /** 取消时间（未取消为 null）。格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：cancelTime */
    private LocalDateTime cancelTime;

    /** 备注 */
    /** 备注 */
    private String remark;
}
