package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.modules.assess.entity.AssessScheme;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;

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
    AssessScheme findByIdAny(@Param("id") Long id);
    int hardDeleteById(@Param("id") Long id);

    int update(AssessScheme scheme);

    int updateStatus(Long id, Integer status);

    /**
     * 状态 CAS（H-13）：带"读取时的状态"作前置条件，返回影响行数。
     * 0 = 已被并发处理，调用方必须判 0 并报错（不能静默成功）。
     */
    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    int softDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<AssessScheme> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
