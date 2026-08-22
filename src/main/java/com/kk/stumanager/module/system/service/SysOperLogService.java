package com.kk.stumanager.module.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.system.dto.SysOperLogQuery;
import com.kk.stumanager.module.system.entity.SysOperLog;

/**
 * 操作日志业务接口（日志是"只读数据"，只提供查询）。
 */
public interface SysOperLogService {

    PageResult<SysOperLog> page(SysOperLogQuery query);
}
