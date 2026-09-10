package com.kk.stumanager.modules.aid.mapper;

import com.kk.stumanager.modules.aid.entity.AidReview;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 评审记录数据访问层（手写 SQL）。SQL 在 resources/mapper/aid/AidReviewMapper.xml。
 * 只有 insert + 查——没有 update/delete（评审留痕铁律，与 leave_approve 同款）；
 * findByBiz 供评审时间线展示。
 */
@Mapper
public interface AidReviewMapper {

    int insert(AidReview review);

    List<AidReview> findByBiz(@Param("bizType") String bizType,
                              @Param("bizId") Long bizId);
}
