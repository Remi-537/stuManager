package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动签到/签退二维码 token（第 60 课）。
 *
 * 【安全定位】token **不是**鉴权凭证：它只回答"哪个活动、什么用途、是否过期"；
 * 学生身份一律由 Sa-Token 登录态认定，因此二维码被拍照外传也不能替他人签到。
 * 有效期由业务配置（当前 10 秒），**生成新码即作废同活动同用途的旧码**。
 */
@Data
public class ActCheckinToken {

    private Long id;
    private Long activityId;
    private String token;
    /** 用途：1签到 2签退 */
    private Integer purpose;
    private LocalDateTime expireTime;
    /** 1有效 2已失效 */
    private Integer status;
    private Long createdBy;
    private LocalDateTime createTime;
}
