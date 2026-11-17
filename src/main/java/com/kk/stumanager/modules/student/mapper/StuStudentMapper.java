package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.vo.StuStudentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 学生档案数据访问层（手写 SQL）。SQL 在 resources/mapper/student/StuStudentMapper.xml。
 *
 * 分页/详情直接返回 VO：五表 LEFT JOIN（档案→账号→班级→学院→专业）一次带全展示字段。
 */
@Mapper
public interface StuStudentMapper {

    /** 分页查询（keyword 模糊 + classId/collegeId/status/userId/classIds 过滤 + 五表 JOIN） */
    List<StuStudentVO> findByQuery(StuStudentQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(StuStudentQuery query);

    /** 按主键查询（五表 JOIN，只查未删除） */
    StuStudentVO findById(Long id);

    /** 不限删除状态查询（编辑/删除前校验用） */
    StuStudent findByIdAny(Long id);

    /** 按账号 ID 查档案（学生本人数据权限用） */
    StuStudent findByUserId(Long userId);

    /** 按学号查档案（综测模板导入按学号匹配；兼容 sys_user.user_no 与 username） */
    StuStudent findByStudentNo(@Param("studentNo") String studentNo);

    /** 按身份证号查档案（学费资助汇总按身份证号匹配；X 大小写不敏感） */
    StuStudent findByIdCard(@Param("idCard") String idCard);

    /** 按姓名查档案列表（征兵导入兜底匹配；可能多条，调用方处理重名） */
    List<StuStudent> findByName(@Param("name") String name);

    /**
     * 按主键批量查档案（消除综测计算/打分导入的 N+1）。
     *
     * 不过滤 deleted（与 findByIdAny 同口径），调用方自行判断；ids 为空时调用方应先短路，不要发空 IN。
     */
    List<StuStudent> findByIds(@Param("ids") List<Long> ids);

    /** 某班级下未删学生姓名列表（删除班级前的引用检查：有学生禁止删） */
    List<String> findStudentNamesByClassId(Long classId);

    /** 新增（useGeneratedKeys 回填主键） */
    int insert(StuStudent student);

    /** 编辑（userId/studentNo 不可改——引用键契约） */
    int update(StuStudent student);

    int syncPartyPoliticalStatus(@Param("id") Long id, @Param("politicalStatus") String politicalStatus);

    /** 逻辑删除 */
    int softDeleteById(Long id);

    /** 彻底删除（物理 DELETE） */
    int hardDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<StuStudent> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

    // ===== 学生归档 =====

    /** 某班级下“毕业 + 未归档 + 未删除”的学生名单（整班归档前核对用） */
    List<StuStudentVO> findArchiveCandidates(@Param("classId") Long classId);

    /** 归档单条（CAS：未删除且未归档）；返回影响行数；status 为归档后的学籍状态 */
    int archiveById(@Param("id") Long id,
                    @Param("status") Integer status,
                    @Param("archiveTime") java.time.LocalDateTime archiveTime,
                    @Param("archiveBy") Long archiveBy,
                    @Param("archiveReason") String archiveReason,
                    @Param("archiveBatchNo") String archiveBatchNo);

}