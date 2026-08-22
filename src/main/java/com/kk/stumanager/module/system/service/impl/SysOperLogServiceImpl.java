package com.kk.stumanager.module.system.service.impl;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.system.dto.SysOperLogQuery;
import com.kk.stumanager.module.system.entity.SysOperLog;
import com.kk.stumanager.module.system.mapper.SysOperLogMapper;
import com.kk.stumanager.module.system.service.SysOperLogService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 操作日志业务实现：查询侧，套路与其它模块一致。
 */
@Service
public class SysOperLogServiceImpl implements SysOperLogService {

    private final SysOperLogMapper sysOperLogMapper;

    public SysOperLogServiceImpl(SysOperLogMapper sysOperLogMapper) {
        this.sysOperLogMapper = sysOperLogMapper;
    }

    @Override
    public PageResult<SysOperLog> page(SysOperLogQuery query) {
        // 分页三步走：默认值 → offset → 总数+列表
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = sysOperLogMapper.findCountByQuery(query);
        List<SysOperLog> list = sysOperLogMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }
}
