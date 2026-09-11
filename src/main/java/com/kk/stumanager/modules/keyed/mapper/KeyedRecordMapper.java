package com.kk.stumanager.modules.keyed.mapper;

import com.kk.stumanager.modules.keyed.entity.KeyedRecord;
import com.kk.stumanager.modules.keyed.vo.KeyedRecordVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 跟踪帮扶记录数据访问层（append-only：只有 insert 与查询）。
 * SQL 在 resources/mapper/keyed/KeyedRecordMapper.xml。
 */
@Mapper
public interface KeyedRecordMapper {

    /** 落库（自增主键回填） */
    int insert(KeyedRecord record);

    /** 某档案的跟踪时间线（按帮扶时间正序，JOIN 帮扶人姓名） */
    List<KeyedRecordVO> findByKeyedId(Long keyedId);
}