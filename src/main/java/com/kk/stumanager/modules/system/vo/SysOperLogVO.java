package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysOperLog;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统操作日志响应模型
 *
 * 系统维护模块操作日志出参 VO：日志由 AOP 切面自动落库，本模型用于分页查询返回。
 */
@Data
public class SysOperLogVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 操作人 ID（未登录动作如登录时为 null） */
    /** 业务字段：userId */
    private Long userId;
    /** 操作人账号（冗余存储便于检索，可空） */
    /** 业务字段：username */
    private String username;
    /** 模块名（如 用户管理） */
    /** 业务字段：module */
    private String module;
    /** 动作名（如 新增用户） */
    /** 业务字段：action */
    private String action;
    /** 被调用方法：类名.方法名（可空） */
    /** 业务字段：method */
    private String method;
    /** 参数摘要（JSON 文本，截断 2000 字符；密码等敏感字段已脱敏） */
    /** 业务字段：params */
    private String params;
    /** 来源 IP（可空） */
    /** 业务字段：ip */
    private String ip;
    /** 操作结果：1成功 0失败 */
    /** 业务字段：result */
    private Integer result;
    /** 失败原因（成功时为 null） */
    /** 业务字段：errorMsg */
    private String errorMsg;
    /** 耗时（毫秒） */
    /** 业务字段：costTime */
    private Long costTime;
    /** 发生时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    public static SysOperLogVO from(SysOperLog log) {
        SysOperLogVO vo = new SysOperLogVO();
        BeanUtils.copyProperties(log, vo);
        return vo;
    }
}
