package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 媒体信息登记入参（教师登记）
 *
 * 登记人由登录态推导；studentId 指定为哪个学生登记。
 */
@Data
public class MediaInfoCreate {

    /** 学生档案ID（必填） */
    @NotNull(message = "学生不能为空")
    private Long studentId;

    /** 平台（必填）：1微信公众号 2抖音 3B站 4微博 5小红书 6其他 */
    @NotNull(message = "平台不能为空")
    @Min(value = 1, message = "平台取值 1~6")
    @Max(value = 6, message = "平台取值 1~6")
    private Integer platform;

    /** 账号名称（必填，最长 100 个字符） */
    @NotBlank(message = "账号名称不能为空")   // 第 41 课：DDL NOT NULL，原 @Size(min=1) 对 null 放行 → 撞库 500
    @Size(max = 100, message = "账号名称最长 100 个字符")
    private String accountName;

    /** 账号链接（可空，最长 500 个字符） */
    @Size(max = 500, message = "账号链接最长 500 个字符")
    private String accountUrl;

    /** 内容类型：1知识分享 2生活记录 3校园宣传 4其他；可空 */
    @Min(value = 1, message = "内容类型取值 1~4")   // 第 41 课：可空字段也要限范围
    @Max(value = 4, message = "内容类型取值 1~4")
    private Integer contentType;

    /** 粉丝数（可空，≥0） */
    @Min(value = 0, message = "粉丝数不能为负")   // 第 41 课：注释承诺 ≥0
    private Integer followerCount;

    /** 状态：0在运营 1已停更 2已注销；可空，默认 0 在运营 */
    @Min(value = 0, message = "状态取值 0~2")
    @Max(value = 2, message = "状态取值 0~2")
    private Integer status;

    /** 备注（可空，最长 500 个字符） */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}