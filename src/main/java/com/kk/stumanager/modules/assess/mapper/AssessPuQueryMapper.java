package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessPuAggregateRow;
import com.kk.stumanager.modules.assess.dto.AssessRosterRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 实时综测成绩取数（只读）：参评花名册与已生效截图 PU 聚合。
 * SQL 在 resources/mapper/assess/AssessPuQueryMapper.xml。
 */
@Mapper
public interface AssessPuQueryMapper {

    /** 参评花名册：数据范围（学院/班级/学生本人）内全部在读、已分班学生。 */
    List<AssessRosterRow> findRosterByScope(@Param("collegeId") Long collegeId,
                                            @Param("classIds") List<Long> classIds,
                                            @Param("userId") Long userId);

    /** 已生效截图 PU：按学生×维度×类别聚合，只含映射到维度的行（类别 9 不计入五维）。 */
    List<AssessPuAggregateRow> findIssuedAggregatesByScope(@Param("academicYear") String academicYear,
                                                           @Param("mappingVersion") String mappingVersion,
                                                           @Param("collegeId") Long collegeId,
                                                           @Param("classIds") List<Long> classIds,
                                                           @Param("userId") Long userId);

    /** 数据范围内有已生效截图 PU 或 B 成绩的学年列表（倒序），用于“全部/分学年”切换。 */
    List<String> findAcademicYearsByScope(@Param("collegeId") Long collegeId,
                                          @Param("classIds") List<Long> classIds,
                                          @Param("userId") Long userId);
}
