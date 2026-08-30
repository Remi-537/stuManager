package com.kk.stumanager.module.student.mapper;

import com.kk.stumanager.module.student.dto.EduMajorQuery;
import com.kk.stumanager.module.student.vo.EduMajorVO;
import org.apache.ibatis.annotations.Mapper;
import com.kk.stumanager.module.student.entity.EduMajor;

import java.util.List;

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

    /** 按编码查询（查重用，查全部含已删） */
    EduMajor findByCode(String majorCode);

    /** 统计某专业下的班级数（删除专业前的引用检查：有班级禁止删） */
    long countClassByMajorId(Long majorId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(EduMajor major);

    /** 编辑（majorCode 不可改；collegeId 可改=调整院系） */
    int update(EduMajor major);

    /** 软删除 */
    int softDeleteById(Long id);

    /** 彻底删除（物理 DELETE） */
    int hardDeleteById(Long id);
}
