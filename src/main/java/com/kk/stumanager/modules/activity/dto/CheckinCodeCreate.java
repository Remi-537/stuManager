package com.kk.stumanager.modules.activity.dto;

import lombok.Data;

/** 生成签到码入参：只决定"这张码是签到码还是签退码"。 */
@Data
public class CheckinCodeCreate {

    /** 二维码用途：1签到 2签退（可空，默认 1 签到；开签退的活动才允许 2） */
    /** 业务字段：purpose */
    private Integer purpose;
}
