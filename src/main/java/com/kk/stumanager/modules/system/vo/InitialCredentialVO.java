package com.kk.stumanager.modules.system.vo;

import lombok.Data;

/**
 * 新建账号后返回的初始凭据。
 *
 * 初始密码只在此响应中出现一次，服务端不保存明文；前端应提示管理员立即转交并提醒本人首次登录改密。
 */
@Data
public class InitialCredentialVO {

    /** 教师=用户 ID；学生=学生档案 ID */
    private Long id;

    /** 登录账号：教师为工号，学生为学号 */
    private String account;

    private String realName;

    /** 初始密码（明文；新建/导入统一 123456，仅建档响应中提示） */
    private String initialPassword;
}
