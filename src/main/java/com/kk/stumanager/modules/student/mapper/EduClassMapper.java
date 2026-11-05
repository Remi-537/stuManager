package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.dto.EduClassQuery;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 班级数据访问层（手写 SQL）。SQL 在 resources/mapper/student/EduClassMapper.xml。
 *
 * 分页/详情直接返回 VO：三表 JOIN 带出的 collegeName/majorName 实体装不下，
 * 返回类型放宽到 VO 是联表查询的常见做法（与 EduMajorMapper 同理）。
 */
@Mapper
public interface EduClassMapper {

    /** 分页查询（keyword 模糊 + collegeId/majorId/grade 过滤 + 三表 JOIN 名称） */
    List<EduClassVO> findByQuery(EduClassQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(EduClassQuery query);

    /**
     * 下拉专用：查全部未删除班级（不分页、无上限、无动态条件）。
     *
     * 与 findByQuery 的区别：固定 WHERE c.deleted = 0，不拼任何过滤条件、不拼 LIMIT——
     * 分页接口有 100 条上限（架构文档 9.2），全校班级超过 100 时下拉会静默丢数据，故单独开此方法。
     * 三表 JOIN 口径与 findByQuery 一致，同样带出 college_name / major_name / counselor_name。
     */
    List<EduClassVO> findAllOptions();

    /** 按主键查询（三表 JOIN 名称，只查未删除） */
    EduClassVO findById(Long id);

    /** 不限删除状态查询（编辑/删除前校验用） */
    EduClass findByIdAny(Long id);

    /** 按编码查最近一条记录，包含已删除；业务解析与查重应使用 findActiveByCode。 */
    @Deprecated
    EduClass findByCode(String classCode);

    /** 按编码查未删除记录，停用记录仍然占用编码。 */
    EduClass findActiveByCode(String classCode);

    /** 按班级名称查未删除记录（可能重名，由调用方结合院系/专业消歧）。 */
    List<EduClass> findActiveByName(@Param("className") String className);

    /** 导入预加载：一次性取出全部未删除班级（全校规模可控，避免每行一次 SQL）。 */
    List<EduClass> findAllActive();

    /** 唯一键冲突后使用当前读，避免可重复读快照看不到并发提交的占用者。 */
    EduClass findActiveByCodeForShare(String classCode);

    /** 某辅导员带的班级 ID 列表（数据权限「本班」：edu_class.counselor_id = 当前用户） */
    List<Long> findIdsByCounselorId(Long counselorId);

    /** 某班级下未删学生姓名列表（删除班级前的引用检查：有学生禁止删，第 9 课加） */
    List<String> findStudentNamesByClassId(Long classId);

    /** 专业跨院移动时同步其下班级的 college_id（评审修复：防班级与专业所属学院失配） */
    int updateCollegeIdByMajorId(@Param("majorId") Long majorId, @Param("collegeId") Long collegeId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(EduClass eduClass);

    /** 编辑（classCode 不可改；collegeId/majorId 可改=转专业/转学院） */
    int update(EduClass eduClass);

    /** 给班级绑定/更换辅导员。 */
    int updateCounselorById(@Param("id") Long id, @Param("counselorId") Long counselorId);

    /** 显式解除班级与辅导员的关联。 */
    int clearCounselorById(Long id);

    /** 逻辑删除 */
    int softDeleteById(Long id);

    /** 彻底删除（物理 DELETE） */
    int hardDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<EduClass> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
