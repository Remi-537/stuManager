package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.vo.AuditStatsVO;

/**
 * 操作日志业务接口（日志是"只读数据"，只提供查询；写入侧由 AOP 切面调用）。
 */
public interface SysOperLogService {

    AuditStatsVO statistics(String range, boolean loginOnly, boolean operationOnly);

    PageResult<SysOperLog> page(SysOperLogQuery query);

    /**
     * 写入一条操作日志（AOP 切面调用）。
     * 实现要求 REQUIRES_NEW 独立事务（整改 #14）：审计日志不得随业务事务回滚，
     * 日志写入失败也不得污染业务事务——"日志绝不影响业务"从注释变成硬保证。
     */
    void saveLog(SysOperLog logRow);
}
