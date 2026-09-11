package com.kk.stumanager.modules.media.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 媒体信息响应模型
 *
 * 用于 GET /media/page（管理列表）与 GET /media/my/page（我的媒体信息）。
 *
 * 联表字段 studentName / studentNo / className / collegeName 联表带出；
 * 平台/状态文案由 Service 翻译。
 */
@Data
public class MediaInfoVO {

    /** 主键 */
    private Long id;

    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    private String studentName;

    /** 学号；联表带出（学号主权在 sys_user.user_no） */
    private String studentNo;

    /** 班级名称；联表带出 */
    private String className;

    /** 学院名称；联表带出 */
    private String collegeName;

    /** 平台：1微信公众号 2抖音 3B站 4微博 5小红书 6其他 */
    private Integer platform;

    /** 平台文案；未回填时为 null */
    private String platformText;

    /** 账号名称 */
    private String accountName;

    /** 账号链接；可空 */
    private String accountUrl;

    /** 内容类型：1知识分享 2生活记录 3校园宣传 4其他 */
    private Integer contentType;

    /** 粉丝数；可空 */
    private Integer followerCount;

    /** 状态：0在运营 1已停更 2已注销 */
    private Integer status;

    /** 状态文案；未回填时为 null */
    private String statusText;

    /** 备注；可空 */
    private String remark;

    /** 登记人姓名；联表带出 */
    private String creatorName;

    /** 创建时间，格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

    /** 更新时间；可空 */
    private LocalDateTime updateTime;
}