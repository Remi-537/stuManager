package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.entity.AwardReview;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 审核记录数据访问层（手写 SQL）。SQL 在 resources/mapper/award/AwardReviewMapper.xml。
 *
 * 【知识点】只有 insert + 查询两个方法——**接口的"缺席"本身就是设计**：
 * 没有 update/delete，别人想改审核记录时连方法都找不到，审计约束靠 API 形状落地。
 */
@Mapper
public interface AwardReviewMapper {

    /** 落一条审核记录（append-only） */
    int insert(AwardReview review);

    /** 某申请的全部审核记录（按时间正序，构成审核时间线） */
    List<AwardReview> findByApplicationId(Long applicationId);
}
