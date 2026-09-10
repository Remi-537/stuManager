package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import org.apache.ibatis.annotations.Mapper;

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
}
