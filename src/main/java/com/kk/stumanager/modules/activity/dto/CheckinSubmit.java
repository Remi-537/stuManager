package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 扫码签到/签退入参。
 *
 * 只带二维码里的随机 token；**学生身份不在这里**——一律由 Sa-Token 登录态认定，
 * 这样二维码被拍照外传也替不了别人签到（设计文档 §11.3）。
 */
@Data
public class CheckinSubmit {

    /** 二维码里的随机 token（必填；10 秒有效，生成新码即作废旧码） */
    /** 业务字段：token */
    @NotBlank(message = "缺少二维码凭证，请重新扫码")
    private String token;
}
