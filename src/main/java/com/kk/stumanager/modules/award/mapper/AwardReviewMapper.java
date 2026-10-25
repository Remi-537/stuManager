package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.entity.AwardReview;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 评奖审核留痕（append-only）。 */
@Mapper
public interface AwardReviewMapper {

    int insert(AwardReview review);

    List<AwardReview> findByApplication(@Param("applicationId") Long applicationId);
}
