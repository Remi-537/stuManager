package com.kk.stumanager.modules.employment.mapper;

import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.vo.EmploymentClassOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 就业升学研究数据访问层（手写 SQL，第 83 课协议台账口径）。
 */
@Mapper
public interface EmploymentInfoMapper {

    /** 填报/导入落库 */
    int insert(EmploymentInfo info);

    /** 按主键查询（未删除） */
    EmploymentInfo findById(Long id);

    /**
     * 按「学生 + 毕业年份 + 去向类型 + 单位 + 申请日期」查未作废记录（导入 upsert 键）。
     *
     * 空值用 {@code <=>} 比较，避免申请日期为空时永远匹配不上。
     */
    EmploymentInfo findDuplicate(@Param("studentId") Long studentId,
                                 @Param("graduateYear") String graduateYear,
                                 @Param("agreementType") Integer agreementType,
                                 @Param("companyName") String companyName,
                                 @Param("applyDate") LocalDate applyDate);

    /** 管理列表 */
    List<EmploymentRecordVO> findByQuery(EmploymentRecordQuery query);

    /** 管理列表计数 */
    long findCountByQuery(EmploymentRecordQuery query);

    /** 导出明细（不分页，按班级/学号排序） */
    List<EmploymentRecordVO> findForExport(EmploymentRecordQuery query);

    /** 编辑协议（status 非空时一并更新确认信息，供导入回写使用） */
    int updateRecord(EmploymentInfo info);

    /** 作废/恢复：invalid 0/1（CAS） */
    int updateInvalid(@Param("id") Long id, @Param("invalid") Integer invalid);

    /** 确认通过：0→1（CAS） */
    int updateConfirmed(@Param("id") Long id, @Param("confirmBy") Long confirmBy);

    /** 驳回：0→2（CAS） */
    int updateRejected(@Param("id") Long id, @Param("confirmBy") Long confirmBy, @Param("rejectReason") String rejectReason);

    /**
     * 去向统计：每个学生取最新一条未作废且已确认记录，按去向类型汇总。
     */
    List<EmploymentStatsVO> statsByAgreementType(@Param("graduateYear") String graduateYear,
                                                 @Param("collegeId") Long collegeId,
                                                 @Param("classIds") List<Long> classIds);

    /**
     * 班级总览：班级 + 班主任 + 班级人数 + 申请/网签/个体工商户数（学生去重）。
     */
    List<EmploymentClassOverviewVO> classOverview(@Param("graduateYear") String graduateYear,
                                                  @Param("collegeId") Long collegeId,
                                                  @Param("classIds") List<Long> classIds,
                                                  @Param("filterCollegeId") Long filterCollegeId,
                                                  @Param("filterClassId") Long filterClassId);
}
