package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.entity.AssessCultureScore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** B 维度录入与按当前花名册批量取数。 */
@Mapper
public interface AssessCultureScoreMapper {
    List<AssessCultureScore> findByStudents(@Param("academicYear") String academicYear,
                                            @Param("studentIds") List<Long> studentIds);
    int upsert(AssessCultureScore score);
}
