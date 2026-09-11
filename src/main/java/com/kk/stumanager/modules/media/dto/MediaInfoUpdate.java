package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 媒体信息编辑入参（教师编辑）
 *
 * 关联学生不可改（与重点建档同款）；其余字段均可覆盖。
 */
@Data
public class MediaInfoUpdate {

    /** 平台：1微信公众号 2抖音 3B站 4微博 5小红书 6其他；可空=不改 */
    private Integer platform;

    /** 账号名称（最长 100 个字符）；可空=不改 */
    @Size(max = 100, message = "账号名称最长 100 个字符")
    private String accountName;

    /** 账号链接（最长 500 个字符）；可空=不改 */
    @Size(max = 500, message = "账号链接最长 500 个字符")
    private String accountUrl;

    /** 内容类型：1知识分享 2生活记录 3校园宣传 4其他；可空=不改 */
    private Integer contentType;

    /** 粉丝数；可空=不改 */
    private Integer followerCount;

    /** 状态：0在运营 1已停更 2已注销；可空=不改 */
    private Integer status;

    /** 备注（最长 500 个字符）；可空=不改 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}