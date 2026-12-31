package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.mapper.SysOperLogMapper;
import com.kk.stumanager.modules.system.service.SysOperLogService;
import com.kk.stumanager.modules.system.vo.AuditStatsVO;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    public AuditStatsVO statistics(String range, boolean loginOnly, boolean operationOnly) {
        LocalDateTime now = LocalDateTime.now();
        boolean hourly = "24h".equals(range);
        int size = hourly ? 24 : "30d".equals(range) ? 30 : 7;
        LocalDateTime start = hourly ? now.truncatedTo(ChronoUnit.HOURS).minusHours(size - 1L)
                : now.toLocalDate().minusDays(size - 1L).atStartOfDay();
        DateTimeFormatter format = DateTimeFormatter.ofPattern(hourly ? "yyyy-MM-dd HH:00" : "yyyy-MM-dd");
        var byBucket = sysOperLogMapper.findTrend(start, hourly, loginOnly, operationOnly).stream()
                .collect(Collectors.toMap(AuditStatsVO.Bucket::bucket, Function.identity()));
        List<AuditStatsVO.Bucket> trend = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String bucket = (hourly ? start.plusHours(i) : start.plusDays(i)).format(format);
            trend.add(byBucket.getOrDefault(bucket, new AuditStatsVO.Bucket(bucket, 0, 0)));
        }
        return new AuditStatsVO(trend,
                loginOnly ? sysOperLogMapper.findLoginHeat(start) : List.of(),
                loginOnly ? List.of() : sysOperLogMapper.findTimeline(now.toLocalDate().atStartOfDay(), operationOnly),
                now.toLocalTime().toSecondOfDay());
    }

    @Override
    public PageResult<SysOperLog> page(SysOperLogQuery query) {
        // 分页三步走：默认值 → offset → 总数+列表
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = sysOperLogMapper.findCountByQuery(query);
        List<SysOperLog> list = sysOperLogMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveLog(SysOperLog logRow) {
        // 整改 #14：REQUIRES_NEW 挂起当前事务、独立开启新事务提交日志。
        // 效果：① 业务回滚时失败日志依然保留（审计不丢）；
        //      ② 日志插入失败只回滚日志事务，异常抛给切面的 catch 吞掉，业务事务不受影响。
        // 注意：REQUIRES_NEW 依赖 Spring 代理——必须跨 bean 调用（Aspect → 本 Service），同类自调用无效。
        sysOperLogMapper.insert(logRow);
    }
}
