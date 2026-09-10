package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体
 *
 * 对应表：sys_oper_log。由 @OperationLog 切面自动写入，记录谁在什么时候做了什么。
 */
@Data
public class SysOperLog {

    /** 主键 ID */
    private Long id;

    /** 操作人 ID（登录动作时为 null） */
    private Long userId;

    /** 操作人账号（冗余存储便于检索） */
    private String username;

    /** 模块名（如 用户管理） */
    private String module;

    /** 动作名（如 新增用户） */
    private String action;

    /** 被调用方法：类名.方法名 */
    private String method;

    /** 参数摘要（JSON，截断 2000 字符；请求对象等不序列化） */
    private String params;

    /** 来源 IP */
    private String ip;

    /** 结果：1成功 0失败 */
    private Integer result;

    /** 失败原因（成功为 null） */
    private String errorMsg;

    /** 耗时（毫秒） */
    private Long costTime;

    /** 发生时间。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
