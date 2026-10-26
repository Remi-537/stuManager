package com.kk.stumanager.modules.aid.mapper;

import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyQuery;
import com.kk.stumanager.modules.aid.entity.AidDifficultyApply;
import com.kk.stumanager.modules.aid.vo.AidDifficultyApplyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 困难认定数据访问层（手写 SQL）。SQL 在 resources/mapper/aid/AidDifficultyApplyMapper.xml。
 * updateResult：认定通过时一次性回填 等级+状态+意见（一次 UPDATE 原子完成）；
 * findLatestPassedByStudent：学生"最近一次已认定"记录——申请资助时的资格依据。
 */
@Mapper
public interface AidDifficultyApplyMapper {

    int insert(AidDifficultyApply apply);

    List<AidDifficultyApplyVO> findByQuery(AidDifficultyApplyQuery query);

    long findCountByQuery(AidDifficultyApplyQuery query);

    AidDifficultyApply findById(Long id);

    AidDifficultyApply findByIdAny(Long id);

    /** 按 ID 批量取附件 JSON（分页结果一次补齐，避免逐行查询） */
    List<AidDifficultyApply> findAttachmentsByIds(@Param("ids") List<Long> ids);

    /**
     * 回填认定结果（等级+状态+意见一次 UPDATE），带状态前置条件做 CAS（第 36 课）。
     *
     * @return 影响行数；0 = 已被并发处理
     */
    int updateResult(@Param("id") Long id,
                     @Param("level") String level,
                     @Param("status") Integer status,
                     @Param("remark") String remark,
                     @Param("fromStatus") Integer fromStatus);

    AidDifficultyApply findLatestPassedByStudent(@Param("studentId") Long studentId);
}
