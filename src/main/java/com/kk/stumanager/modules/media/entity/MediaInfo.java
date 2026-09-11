package com.kk.stumanager.modules.media.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 媒体信息实体：与 media_info 表一一对应。
 *
 * 【设计说明：教师登记型模块】由教师登记学生的社交媒体账号信息，
 * 用于学院掌握学生网络发声渠道。学生仅可查看本人记录，不可自行登记。
 *
 * 【三列冗余同源】student_id/class_id/college_id 与重点建档、应征同款：
 * 范围过滤只看冗余列，登记时从学生档案带出，保证一致性。
 */
@Data
public class MediaInfo {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 平台：1微信公众号 2抖音 3B站 4微博 5小红书 6其他 */
    private Integer platform;

    /** 账号名称 */
    private String accountName;

    /** 账号链接（可空） */
    private String accountUrl;

    /** 内容类型：1知识分享 2生活记录 3校园宣传 4其他 */
    private Integer contentType;

    /** 粉丝数（可空） */
    private Integer followerCount;

    /** 状态：0在运营 1已停更 2已注销 */
    private Integer status;

    /** 备注（可空） */
    private String remark;

    /** 登记人用户ID */
    private Long creatorId;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}