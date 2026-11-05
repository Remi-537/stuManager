package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.vo.EduMajorVO;
import org.apache.ibatis.annotations.Mapper;
import com.kk.stumanager.modules.student.entity.EduMajor;

import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 专业数据访问层（手写 SQL）。SQL 在 resources/mapper/student/EduMajorMapper.xml。
 *
 * 注意：分页查询直接返回 VO（含 JOIN 带出的 collegeName）——联表查询时
 * 实体装不下"别的表的字段"，返回类型放宽到 VO 是常见做法。
 */
@Mapper
public interface EduMajorMapper {

    /** 分页查询（keyword 模糊 + collegeId 过滤 + JOIN 学院名） */
    List<EduMajorVO> findByQuery(EduMajorQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(EduMajorQuery query);

    /** 按主键查询（JOIN 学院名，只查未删除） */
    EduMajorVO findById(Long id);

    /** 不限删除状态查询（彻底删除校验用） */
    EduMajor findByIdAny(Long id);

    /** 按编码查最近一条记录，包含已删除；业务解析与查重应使用 findActiveByCode。 */
    @Deprecated
    EduMajor findByCode(String majorCode);

    /** 按编码查未删除记录，停用记录仍然占用编码。 */
    EduMajor findActiveByCode(String majorCode);

    /** 按专业名称查未删除记录（可能重名，由调用方结合学院消歧）。 */
    List<EduMajor> findActiveByName(@Param("majorName") String majorName);

    /** 导入预加载：一次性取出全部未删除专业。 */
    List<EduMajor> findAllActive();

    /** 唯一键冲突后使用当前读，避免可重复读快照看不到并发提交的占用者。 */
    EduMajor findActiveByCodeForShare(String majorCode);

    /** 某专业下未删除的班级名列表（删除专业前提示关联名单用；只统计未删除的） */
    List<String> findClassNamesByMajorId(Long majorId);

    /** 某专业下全部班级名（含已软删；彻底删除专业前检查外键占用） */
    List<String> findClassNamesByMajorIdAny(Long majorId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(EduMajor major);

    /** 编辑（majorCode 不可改；collegeId 可改=调整院系） */
    int update(EduMajor major);

    /** 逻辑删除 */
    int softDeleteById(Long id);

    /** 彻底删除（物理 DELETE） */
    int hardDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<EduMajor> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}