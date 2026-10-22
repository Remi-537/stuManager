package com.kk.stumanager.modules.org.mapper;

import com.kk.stumanager.modules.org.dto.OrgUnitQuery;
import com.kk.stumanager.modules.org.entity.OrgUnit;
import com.kk.stumanager.modules.org.vo.OrgUnitTreeVO;
import com.kk.stumanager.modules.org.vo.OrgUnitVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 组织 Mapper（org_unit）。
 *
 * XML：resources/mapper/org/OrgUnitMapper.xml。树不分页，findList 平铺返回后由 Service 组装 children；
 * 负责人/在册人数用标量子查询带出，避免 GROUP BY 与树组装互相纠缠。
 */
@Mapper
public interface OrgUnitMapper {

    /** 新增（useGeneratedKeys 回填 id） */
    int insert(OrgUnit unit);

    /** 编辑可变字段（名称/指导老师/简介/成立日期/排序；编号与类型建后不可改） */
    int update(OrgUnit unit);

    /** 状态流转（正常→已解散） */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /** 状态流转（CAS：仅当前状态 = fromStatus 时生效；返回 0 = 已被并发处理，M-16） */
    int updateStatusIf(@Param("id") Long id, @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /** 逻辑删除 */
    int softDeleteById(@Param("id") Long id);

    /** 按主键查实体（含已删除行，Service 自行判断） */
    OrgUnit findByIdAny(@Param("id") Long id);

    /** 详情（含学院名/负责人拼接/在册人数） */
    OrgUnitVO findDetailById(@Param("id") Long id);

    /** 树数据源（按数据范围过滤，平铺返回） */
    List<OrgUnitTreeVO> findList(OrgUnitQuery query);

    /** 编号是否已存在（excludeId 为编辑时排除自身，可空） */
    int countByCode(@Param("unitCode") String unitCode, @Param("excludeId") Long excludeId);
    OrgUnit findActiveByCode(@Param("unitCode") String unitCode);
    OrgUnit findActiveByCodeForShare(@Param("unitCode") String unitCode);

    /** 同学院同名组织数（excludeId 同上） */
    int countSameName(@Param("unitName") String unitName, @Param("collegeId") Long collegeId,
                      @Param("excludeId") Long excludeId);

    /** 子组织数（删除前检查：有子组织不允许直接删） */
    int countChildUnits(@Param("parentId") Long parentId);

    /** 批量取子组织 ID（学生会负责人管到下属部门） */
    List<Long> findChildUnitIds(@Param("parentIds") List<Long> parentIds);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<OrgUnit> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
