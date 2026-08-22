package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体：与 sys_oper_log 表一一对应（AOP 切面写入）。
 */
@Data
public class SysOperLog {

    private Long id;

    /** 操作人 ID（登录动作时为 null） */
    private Long userId;

    /** 操作人账号（冗余存储，检索方便，免 join） */
    private String username;

    /** 模块名（来自 @OperationLog.module） */
    private String module;

    /** 动作名（来自 @OperationLog.action） */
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

    /** 发生时间 */
    private LocalDateTime createTime;
}
