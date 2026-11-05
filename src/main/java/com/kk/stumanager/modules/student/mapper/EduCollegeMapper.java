package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.entity.EduCollege;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 学院数据访问层（手写 SQL 风格）。SQL 在 resources/mapper/student/EduCollegeMapper.xml。
 */
@Mapper
public interface EduCollegeMapper {

    /** 分页查询（keyword 模糊 编码/名称；deleted 条件式，Service 默认 0） */
    List<EduCollege> findByQuery(EduCollegeQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(EduCollegeQuery query);

    /** 按主键查询（只查未删除） */
    EduCollege findById(Long id);

    /** 按编码查最近一条记录，包含已删除；业务解析与查重应使用 findActiveByCode。 */
    @Deprecated
    EduCollege findByCode(String collegeCode);

    /** 按编码查未删除记录，停用记录仍然占用编码。 */
    EduCollege findActiveByCode(String collegeCode);

    /** 按学院名称查未删除记录（可能重名，由调用方判重）。 */
    List<EduCollege> findActiveByName(@Param("collegeName") String collegeName);

    /** 导入预加载：一次性取出全部未删除学院。 */
    List<EduCollege> findAllActive();

    /** 唯一键冲突后使用当前读，避免可重复读快照看不到并发提交的占用者。 */
    EduCollege findActiveByCodeForShare(String collegeCode);

    /** 某学院下未删除的专业名列表（删除学院前提示关联名单用；只统计未删除的） */
    List<String> findMajorNamesByCollegeId(Long collegeId);

    /** 某学院下全部专业名（含已软删；彻底删除学院前检查外键占用） */
    List<String> findMajorNamesByCollegeIdAny(Long collegeId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(EduCollege college);

    /** 编辑（collegeCode 不可改） */
    int update(EduCollege college);

    /** 逻辑删除：deleted 置 1 */
    int softDeleteById(Long id);

    /** 不限删除状态查询（彻底删除前校验"是否已先软删"用） */
    EduCollege findByIdAny(Long id);

    /** 彻底删除：物理 DELETE（调用方保证已先软删） */
    int hardDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<EduCollege> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}