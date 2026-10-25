package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessPuAggregateRow;
import com.kk.stumanager.modules.assess.dto.AssessRosterRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 实时综测成绩取数（只读）：参评花名册与已到账活动 PU 聚合。
 * SQL 在 resources/mapper/assess/AssessPuQueryMapper.xml。
 */
@Mapper
public interface AssessPuQueryMapper {

    /** 参评花名册：数据范围（学院/班级/学生本人）内全部在读、已分班学生。 */
    List<AssessRosterRow> findRosterByScope(@Param("collegeId") Long collegeId,
                                            @Param("classIds") List<Long> classIds,
                                            @Param("userId") Long userId);

    /** 已到账活动 PU：按学生×维度×类别聚合，只含映射到维度的行。 */
    List<AssessPuAggregateRow> findIssuedAggregatesByScope(@Param("academicYear") String academicYear,
                                                           @Param("mappingVersion") String mappingVersion,
                                                           @Param("collegeId") Long collegeId,
                                                           @Param("classIds") List<Long> classIds,
                                                           @Param("userId") Long userId);
}
