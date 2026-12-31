package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.vo.AuditStatsVO;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 操作日志数据访问层。SQL 在 resources/mapper/system/SysOperLogMapper.xml。
 */
@Mapper
public interface SysOperLogMapper {

    /** 插入一条日志（AOP 切面调用，失败也不影响主流程） */
    int insert(SysOperLog log);

    /** 分页查询（keyword 模糊 module/action/username） */
    List<SysOperLog> findByQuery(SysOperLogQuery query);

    /** 统计总数 */
    long findCountByQuery(SysOperLogQuery query);

    List<AuditStatsVO.Bucket> findTrend(@Param("start") LocalDateTime start,
                                      @Param("hourly") boolean hourly, @Param("loginOnly") boolean loginOnly,
                                      @Param("operationOnly") boolean operationOnly);

    List<AuditStatsVO.HeatCell> findLoginHeat(@Param("start") LocalDateTime start);

    List<AuditStatsVO.TimelineEntry> findTimeline(@Param("start") LocalDateTime start,
                                                 @Param("operationOnly") boolean operationOnly);
}
