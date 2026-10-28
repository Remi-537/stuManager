package com.kk.stumanager.modules.keyed.mapper;

import com.kk.stumanager.modules.keyed.dto.KeyedCaseQuery;
import com.kk.stumanager.modules.keyed.entity.KeyedAttachment;
import com.kk.stumanager.modules.keyed.entity.KeyedStudent;
import com.kk.stumanager.modules.keyed.vo.KeyedAttachmentVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseDetailVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 重点关注数据访问层（手写 SQL）。SQL 在 resources/mapper/keyed/KeyedStudentMapper.xml。
 */
@Mapper
public interface KeyedStudentMapper {

    /** 建档落库（自增主键回填；状态由 SQL 写死 0 在档） */
    int insert(KeyedStudent keyedStudent);

    /** 按主键查询（未删除） */
    KeyedStudent findById(Long id);

    /** 追加跟踪记录前锁定主表行（FOR UPDATE，须在事务内调用） */
    KeyedStudent findByIdForUpdate(Long id);

    /** 详情（JOIN 学生/班级/学院/建档人/解除人） */
    KeyedCaseDetailVO findDetailById(Long id);

    /** 同一学生同类别"在档"查重（防重复建档） */
    KeyedStudent findActiveByStudentAndCategory(@Param("studentId") Long studentId, @Param("category") Integer category);

    /** 分页列表（含跟踪记录条数子查询） */
    List<KeyedCaseVO> findByQuery(KeyedCaseQuery query);

    /** 分页计数（与列表共用 scope 片段） */
    long findCountByQuery(KeyedCaseQuery query);

    /** 编辑基础信息（类别/等级/原因） */
    int update(KeyedStudent keyedStudent);

    /** 解除：状态 0→1 + 解除信息一次写入（CAS：WHERE status=0，影响行数 0 = 已被解除） */
    int updateResolved(@Param("id") Long id, @Param("resolveReason") String resolveReason,
                       @Param("resolveBy") Long resolveBy);

    /** 逻辑删除 */
    int updateDeleted(@Param("id") Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<KeyedStudent> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

    /** 批量保存档案附件（文件本体已由 /file/upload 落盘，这里只存元数据） */
    int batchInsertAttachments(@Param("keyedId") Long keyedId,
                               @Param("items") List<KeyedAttachment> items);

    /** 查询档案附件（按上传顺序） */
    List<KeyedAttachmentVO> findAttachmentsByKeyedId(@Param("keyedId") Long keyedId);

    /** 清空档案附件（编辑时整体替换用） */
    int deleteAttachmentsByKeyedId(@Param("keyedId") Long keyedId);

}