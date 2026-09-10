package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.entity.AssessSchemeIndicator;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 方案-指标-权重数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessSchemeIndicatorMapper.xml。
 * 编辑方案 = deleteBySchemeId 清旧 + insertBatch 重建（方案未启用时权重可整批重配）；
 * sumWeight 是启用校验（权重和=100）与计算（Σ得分×权重/100）的数据源。
 */
@Mapper
public interface AssessSchemeIndicatorMapper {

    /** 批量插入方案的全部"指标+权重"行（foreach 一条 INSERT） */
    int insertBatch(@Param("list") List<AssessSchemeIndicator> list);

    /** 按方案清权重（编辑重建用；同时物理删除——中间表不是审计数据） */
    int deleteBySchemeId(@Param("schemeId") Long schemeId);

    /** 方案的全部权重行（含指标 ID 与权重） */
    List<AssessSchemeIndicator> findBySchemeId(@Param("schemeId") Long schemeId);

    /** 方案权重之和（启用校验：=100 才放行） */
    java.math.BigDecimal sumWeightBySchemeId(@Param("schemeId") Long schemeId);
}
