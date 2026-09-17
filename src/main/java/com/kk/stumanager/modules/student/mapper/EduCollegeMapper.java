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

    /** 按编码查询（新增查重/编辑校验；查全部含已删，防软删后同码重建） */
    EduCollege findByCode(String collegeCode);

    /** 某学院下未删除的专业名列表（删除学院前提示关联名单用；只统计未删除的） */
    List<String> findMajorNamesByCollegeId(Long collegeId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(EduCollege college);

    /** 编辑（collegeCode 不可改） */
    int update(EduCollege college);

    /** 软删除：deleted 置 1 */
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