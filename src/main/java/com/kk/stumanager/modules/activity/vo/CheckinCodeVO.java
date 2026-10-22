package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

/** 签到/签退二维码响应（第 60 课）：token 60 秒有效，生成即作废旧码。 */
@Data
public class CheckinCodeVO {

    /** 二维码随机 token（60 秒有效；非鉴权凭证，身份仍由 Sa-Token 登录态认定） */
    /** 业务字段：token */
    private String token;
    /** 过期时间（ISO-8601）；小程序倒计时到 0 自动换新码 */
    /** 业务字段：expireTime */
    private String expireTime;
    /** 二维码内容（形如 {前端地址}/#/checkin?t=token；手机相机扫开即进 H5 签到页） */
    /** 业务字段：qrContent */
    private String qrContent;
    /** 二维码图片地址（后端 zxing 生成 PNG 并落文件存储；生成失败为 null，前端用 qrContent 兜底） */
    /** 业务字段：qrImageUrl */
    private String qrImageUrl;
}
