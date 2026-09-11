package com.kk.stumanager.modules.employment.mapper;

import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 就业升学数据访问层（手写 SQL）。
 */
@Mapper
public interface EmploymentInfoMapper {

    /** 填报落库 */
    int insert(EmploymentInfo info);

    /** 按主键查询（未删除） */
    EmploymentInfo findById(Long id);

    /** 某学生某年在途记录（状态非驳回；查重用） */
    EmploymentInfo findActiveByStudentAndYear(@Param("studentId") Long studentId, @Param("graduateYear") String graduateYear);

    /** 管理列表 */
    List<EmploymentRecordVO> findByQuery(EmploymentRecordQuery query);

    /** 管理列表计数 */
    long findCountByQuery(EmploymentRecordQuery query);

    /** 确认通过：0→1（CAS） */
    int updateConfirmed(@Param("id") Long id, @Param("confirmBy") Long confirmBy);

    /** 驳回：0→2（CAS） */
    int updateRejected(@Param("id") Long id, @Param("confirmBy") Long confirmBy, @Param("rejectReason") String rejectReason);

    /** 统计：按去向类型汇总已确认记录 */
    List<EmploymentStatsVO> statsByDestinationType(@Param("graduateYear") String graduateYear,
                                                    @Param("collegeId") Long collegeId,
                                                    @Param("classIds") List<Long> classIds);
}