package com.kk.stumanager.modules.system.vo;

import lombok.Data;

/**
 * 带 token 的登录响应（小程序/F5 等无 Cookie 客户端专用）。
 *
 * Web 端登录态是 Sa-Token 的 HttpOnly Cookie（前端读不到、也不需要读）；
 * 小程序没有 Cookie 容器，必须显式拿到 token 并在后续请求的 `satoken` 请求头里带上，
 * 因此单独提供本响应模型（服务端 `sa-token.is-read-header: true`）。
 */
@Data
public class AuthTokenVO {

    /** Sa-Token 会话凭证（客户端存 storage，后续请求头 `satoken: <token>`） */
    /** 业务字段：token */
    private String token;

    /** 当前用户（含 roles/perms，供前端做菜单与按钮显隐） */
    /** 业务字段：user */
    private SysUserVO user;
}
