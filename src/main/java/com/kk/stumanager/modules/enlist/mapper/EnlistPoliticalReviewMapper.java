package com.kk.stumanager.modules.enlist.mapper;

import com.kk.stumanager.modules.enlist.dto.EnlistPoliticalQuery;
import com.kk.stumanager.modules.enlist.entity.EnlistPoliticalReview;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 征兵政审统计数据访问层。SQL 在 resources/mapper/enlist/EnlistPoliticalReviewMapper.xml。
 */
@Mapper
public interface EnlistPoliticalReviewMapper {

    /** 导入落库（自增主键回填） */
    int insert(EnlistPoliticalReview review);

    /** 分页查询（年份 + 关键词 + 数据范围） */
    List<EnlistPoliticalVO> findByQuery(EnlistPoliticalQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(EnlistPoliticalQuery query);
}
