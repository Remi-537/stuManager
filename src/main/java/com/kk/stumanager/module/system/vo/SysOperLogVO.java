package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysOperLog;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统操作日志响应模型
 *
 * <p>系统维护模块操作日志出参 VO：日志由 AOP 切面自动落库，本模型用于分页查询返回。</p>
 */
@Data
public class SysOperLogVO {

    /** 主键 ID（来自 sys_oper_log.id，不会为 null） */
    private Long id;
    /** 操作人 ID（来自 sys_oper_log.user_id，指向 sys_user.id；未登录动作如登录时为 null） */
    private Long userId;
    /** 操作人账号（来自 sys_oper_log.username，冗余存储便于检索，可为 null） */
    private String username;
    /** 模块名（来自 sys_oper_log.module，取自 @OperationLog.module，如 用户管理，不会为 null） */
    private String module;
    /** 动作名（来自 sys_oper_log.action，取自 @OperationLog.action，如 新增用户，不会为 null） */
    private String action;
    /** 被调用方法：类名.方法名（来自 sys_oper_log.method，可为 null） */
    private String method;
    /** 参数摘要（来自 sys_oper_log.params，JSON 文本，超长截断 2000 字符；密码等敏感字段已脱敏，可为 null） */
    private String params;
    /** 来源 IP（来自 sys_oper_log.ip，可为 null） */
    private String ip;
    /** 操作结果：1成功 0失败（来自 sys_oper_log.result，不会为 null，数据库默认 1） */
    private Integer result;
    /** 失败原因（来自 sys_oper_log.error_msg，成功时为 null） */
    private String errorMsg;
    /** 耗时（单位：毫秒，来自 sys_oper_log.cost_time，不会为 null，默认 0） */
    private Long costTime;
    /** 发生时间（来自 sys_oper_log.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    public static SysOperLogVO from(SysOperLog log) {
        SysOperLogVO vo = new SysOperLogVO();
        BeanUtils.copyProperties(log, vo);
        return vo;
    }
}
