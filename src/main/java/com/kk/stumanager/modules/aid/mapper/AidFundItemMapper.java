package com.kk.stumanager.modules.aid.mapper;

import com.kk.stumanager.modules.aid.dto.AidFundItemQuery;
import com.kk.stumanager.modules.aid.entity.AidFundItem;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 资助项目数据访问层（手写 SQL）。SQL 在 resources/mapper/aid/AidFundItemMapper.xml。
 * 项目表有"编辑全字段"的 update（项目信息可改，与审计表不同）；
 * 状态推进用专用 updateStatus（合法转移由 Service 用 AidFundStatus 校验）。
 */
@Mapper
public interface AidFundItemMapper {

    int insert(AidFundItem item);

    List<AidFundItem> findByQuery(AidFundItemQuery query);

    long findCountByQuery(AidFundItemQuery query);

    AidFundItem findById(Long id);

    AidFundItem findByIdAny(Long id);

    int update(AidFundItem item);

    int updateStatus(Long id, Integer status);

    int softDeleteById(Long id);
}
