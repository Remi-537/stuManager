package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.modules.assess.entity.AssessScheme;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 测评方案数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessSchemeMapper.xml。
 * 方案是全院统一的（所有角色同一套方案）——分页无数据范围条件；
 * 状态推进用专用 updateStatus（合法转移由 Service 用 AssessSchemeStatus 校验）。
 */
@Mapper
public interface AssessSchemeMapper {

    int insert(AssessScheme scheme);

    List<AssessScheme> findByQuery(AssessSchemeQuery query);

    long findCountByQuery(AssessSchemeQuery query);

    AssessScheme findById(Long id);

    int update(AssessScheme scheme);

    int updateStatus(Long id, Integer status);

    int softDeleteById(Long id);
}
