package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.entity.AssessIndicator;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 测评指标数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessIndicatorMapper.xml。
 * 指标库全学年复用、体量小（十几行）——组树用 findAll 一次全查，内存按 parentId 分组
 * （对比递归 SQL：N=13 时性能无差，但代码可读可测）。
 */
@Mapper
public interface AssessIndicatorMapper {

    int insert(AssessIndicator indicator);

    /** 全量查询（组树 + 引用保护判断用；只查未删除） */
    List<AssessIndicator> findAll();

    AssessIndicator findById(Long id);

    int update(AssessIndicator indicator);

    int softDeleteById(Long id);

    /** 引用保护：该指标是否已被任一方案选用（>0 禁止删除——防方案权重悬空） */
    long countRefInSchemes(@Param("indicatorId") Long indicatorId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<AssessIndicator> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}