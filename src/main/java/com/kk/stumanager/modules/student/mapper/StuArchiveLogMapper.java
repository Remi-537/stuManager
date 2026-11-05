package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.entity.StuArchiveLog;
import com.kk.stumanager.modules.student.vo.StuArchiveLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 学生归档日志数据访问层。
 */
@Mapper
public interface StuArchiveLogMapper {

    /** 批量写入归档日志（单条归档也走这里，统一一条 SQL） */
    int insertBatch(@Param("logs") List<StuArchiveLog> logs);

    /** 某学生的归档历史，按时间倒序 */
    List<StuArchiveLogVO> findByStudentId(@Param("studentId") Long studentId);
}
