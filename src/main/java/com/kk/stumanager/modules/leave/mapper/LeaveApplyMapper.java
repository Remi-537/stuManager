package com.kk.stumanager.modules.leave.mapper;

import com.kk.stumanager.modules.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.modules.leave.entity.LeaveApply;
import com.kk.stumanager.modules.leave.vo.LeaveApplyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 请假申请数据访问层（手写 SQL，XML 在 resources/mapper/leave/LeaveApplyMapper.xml）。
 *
 * 本课知识点：
 * ① 多参数 Mapper 方法必须用 @Param 给参数起名（单 POJO 才能直接 #{字段}）——踩坑 13；
 * ② 分页查询直接返回 VO：列表需要"类型文案"（字典表字段），实体装不下 → XML 里 JOIN 并映射到 VO。
 */
@Mapper
public interface LeaveApplyMapper {

    /** 新增申请（XML 里 useGeneratedKeys 回填自增主键到 apply.id） */
    int insert(LeaveApply apply);

    /** 按主键查询（只查未删除；单参数，XML 直接 #{id}，不需要 @Param） */
    LeaveApply findById(Long id);

    /** 某学生的请假申请分页（JOIN 字典表带出类型文案，返回 VO） */
    List<LeaveApplyVO> findPageByStudentId(@Param("studentId") Long studentId,
                                           @Param("offset") long offset,
                                           @Param("pageSize") int pageSize);

    /** 同条件统计总数（分页配套） */
    long findCountByStudentId(@Param("studentId") Long studentId);

    // ===== 第 12 课：审批 =====

    /** 审批列表分页（JOIN 学生名/班级名 + 字典类型文案；classIds/collegeId 为数据权限范围条件，可空） */
    List<LeaveApplyVO> findByQuery(LeaveApplyQuery query);

    /** 审批列表同条件统计总数 */
    long findCountByQuery(LeaveApplyQuery query);

    /** 审批：只改状态（状态机转移由 Service 校验后调用） */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 审批状态 CAS：带"读取时的状态"作为前置条件（第 36 课）。
     *
     * @return 影响行数；0 = 已被并发审批（调用方必须判 0 报错，否则会插两条审批记录、结论互相覆盖）
     */
    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);
}
