package com.kk.stumanager.modules.aid.mapper;

import com.kk.stumanager.modules.aid.dto.AidApplicationQuery;
import com.kk.stumanager.modules.aid.entity.AidApplication;
import com.kk.stumanager.modules.aid.vo.AidApplicationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 资助申请数据访问层（手写 SQL）。SQL 在 resources/mapper/aid/AidApplicationMapper.xml。
 * 三个统计方法（名额/去重/删除保护的核心数据源）：
 * countApprovedByFundItem（已通过数 vs 名额）、countByStudentAndFundItem（同项目去重）、
 * countByFundItem（有人申请过禁止删项目）。
 */
@Mapper
public interface AidApplicationMapper {

    int insert(AidApplication application);

    List<AidApplicationVO> findByQuery(AidApplicationQuery query);

    long findCountByQuery(AidApplicationQuery query);

    AidApplication findById(Long id);

    AidApplication findByIdAny(Long id);

    /** 按 ID 批量取附件 JSON（分页结果一次补齐，避免逐行查询） */
    List<AidApplication> findAttachmentsByIds(@Param("ids") List<Long> ids);

    int updateStatus(Long id, Integer status);

    /**
     * 状态 CAS：带"读取时的状态"作为前置条件（第 36 课）。
     *
     * @return 影响行数；0 = 已被并发处理（调用方必须判 0 并报错，不能静默成功）
     */
    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    long countApprovedByFundItem(@Param("fundItemId") Long fundItemId);

    long countByStudentAndFundItem(@Param("studentId") Long studentId,
                                   @Param("fundItemId") Long fundItemId);

    long countByFundItem(@Param("fundItemId") Long fundItemId);
}
