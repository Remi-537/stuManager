package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.modules.assess.entity.AssessScheme;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 测评方案数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessSchemeMapper.xml。
 * 第 43 课"方案院级化"：方案带归属学院，分页按 Service 填充的 filterCollegeId 收敛
 * （admin 传 null 不限；列表与计数共用 XML 里的 <sql id="schemeScope"> 片段保持对称）；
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
