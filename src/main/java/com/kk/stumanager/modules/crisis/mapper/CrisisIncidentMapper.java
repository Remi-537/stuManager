package com.kk.stumanager.modules.crisis.mapper;

import com.kk.stumanager.modules.crisis.dto.CrisisIncidentQuery;
import com.kk.stumanager.modules.crisis.entity.CrisisAttachment;
import com.kk.stumanager.modules.crisis.entity.CrisisIncident;
import com.kk.stumanager.modules.crisis.vo.CrisisAttachmentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentDetailVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisInvolvedStudentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisStatsItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 突发事件数据访问层（手写 SQL）。SQL 在 resources/mapper/crisis/CrisisIncidentMapper.xml。
 *
 * 【设计说明：统计方法为什么也放这里】三条 GROUP BY 统计与列表查询共用同一套范围条件，
 * 放在同一个 Mapper 里可以复用 &lt;sql id="scope"&gt; 片段——**SQL 片段复用是 MyBatis 的 DRY**。
 */
@Mapper
public interface CrisisIncidentMapper {

    /** 上报落库（自增主键回填） */
    int insert(CrisisIncident incident);

    /** 按主键查询（未删除） */
    CrisisIncident findById(Long id);

    /** 详情（JOIN 学生/班级/学院/上报人，不含时间线与总结——那两张表由 Service 另查） */
    CrisisIncidentDetailVO findDetailById(Long id);

    /** 分页列表（含处置记录条数子查询） */
    List<CrisisIncidentVO> findByQuery(CrisisIncidentQuery query);

    long findCountByQuery(CrisisIncidentQuery query);

    /** 追加处置记录前锁定主表行（FOR UPDATE，须在事务内调用） */
    CrisisIncident findByIdForUpdate(Long id);

    /** 状态流转 CAS（合法转移由 Service 用 CrisisStatus 校验；带期望前置状态） */
    int updateStatusIf(@Param("id") Long id, @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /** 标记已处置：状态推进 + 写处置结论（一条 UPDATE 原子完成） */
    int updateHandled(@Param("id") Long id, @Param("conclusion") String conclusion);

    /** 今天已生成的事件编号数量（编号流水用：CJ+日期+3 位序号） */
    long countByNoPrefix(@Param("prefix") String prefix);

    /** 涉及学生（详情展示：姓名/学号/班级/学院，不含内部 ID） */
    List<CrisisInvolvedStudentVO> findInvolvedStudents(@Param("ids") List<Long> ids);

    /** 上报时批量写入附件元数据（文件本体在 FileService） */
    int batchInsertAttachments(@Param("incidentId") Long incidentId,
                               @Param("items") List<CrisisAttachment> items);

    /** 详情附件（按上传顺序） */
    List<CrisisAttachmentVO> findAttachmentsByIncidentId(@Param("incidentId") Long incidentId);

    /** 统计：按类型分组 */
    List<CrisisStatsItemVO> countGroupByType(CrisisIncidentQuery query);

    /** 统计：按等级分组 */
    List<CrisisStatsItemVO> countGroupByLevel(CrisisIncidentQuery query);

    /** 统计：按学院分组（带学院名） */
    List<CrisisStatsItemVO> countGroupByCollege(CrisisIncidentQuery query);
}
