package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.entity.AwardItem;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 评奖奖项数据访问（XML：resources/mapper/award/AwardItemMapper.xml）。 */
@Mapper
public interface AwardItemMapper {

    int insert(AwardItem item);

    int update(AwardItem item);

    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /** 仅草稿可软删。 */
    int softDelete(@Param("id") Long id);

    AwardItem findByIdAny(@Param("id") Long id);

    /** 同一奖项的审核共用父行锁，锁持有到事务结束。 */
    AwardItem findByIdForUpdate(@Param("id") Long id);

    AwardItemVO findById(@Param("id") Long id);

    List<AwardItemVO> findPage(AwardItemQuery query);

    long countPage(AwardItemQuery query);

    /** 学生可申报的奖项：本院 + 申报中 + 未删除。 */
    List<AwardItemVO> findApplyingByCollege(@Param("collegeId") Long collegeId);
}
