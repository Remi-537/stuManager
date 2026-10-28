package com.kk.stumanager.modules.enlist.mapper;

import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 应征登记数据访问层（手写 SQL）。SQL 在 resources/mapper/enlist/EnlistRecordMapper.xml。
 *
 * 【知识点：状态流转全部走 CAS UPDATE】每一步推进都带"期望状态"前置条件
 * （WHERE status = 读取时的状态），影响行数 0 即并发冲突（第 36 课口径）。
 */
@Mapper
public interface EnlistRecordMapper {

    /** 登记落库（自增主键回填；状态由 SQL 写死 0 已登记） */
    int insert(EnlistRecord record);

    /** 导入落库：带全部花名册/资助字段，状态写 3 已入伍 */
    int insertImported(EnlistRecord record);

    /** 按主键查询（未删除） */
    EnlistRecord findById(Long id);

    /** 某学生某年最新一条记录（不限状态，导入时决定更新旧记录还是新建） */
    EnlistRecord findLatestByStudentAndYear(@Param("studentId") Long studentId, @Param("applyYear") String applyYear);

    /** 某学生某年在途记录（状态非驳回；查重用），不存在返回 null */
    EnlistRecord findActiveByStudentAndYear(@Param("studentId") Long studentId, @Param("applyYear") String applyYear);

    /** 管理列表（数据范围条件由 Service 填充） */
    List<EnlistRecordVO> findByQuery(EnlistRecordQuery query);

    /** 管理列表计数（与列表共用 scope 片段） */
    long findCountByQuery(EnlistRecordQuery query);

    /** 详情（联表带出学生/班级/学院/专业/审核人） */
    EnlistRecordVO findVoById(Long id);

    /** 教师端全量维护花名册/资助字段（null 即清空） */
    int updateRecordInfo(EnlistRecord record);

    /** 花名册导入更新：只覆盖花名册字段，保留资助字段 */
    int updateRosterImport(EnlistRecord record);

    /** 学费资助导入更新：只覆盖资助/复学字段，保留花名册联系人字段 */
    int updateTuitionImport(EnlistRecord record);

    /** 学费补偿导入更新：只覆盖补偿/持卡字段（第 81 课） */
    int updateCompensationImport(EnlistRecord record);

    /** 助学金导入更新：只覆盖助学金/退役身份字段（第 81 课） */
    int updateGrantImport(EnlistRecord record);

    /** 信息采集表导入更新：只覆盖家长/优待金字段（第 81 课） */
    int updateFamilyImport(EnlistRecord record);

    /** 初审：0→1 + 初审信息一次写入（CAS：WHERE status=0） */
    int updateConfirmed(@Param("id") Long id, @Param("confirmBy") Long confirmBy, @Param("opinion") String opinion);

    /** 终审：1→2 + 终审信息一次写入（CAS：WHERE status=1） */
    int updateAudited(@Param("id") Long id, @Param("auditBy") Long auditBy, @Param("opinion") String opinion);

    /** 驳回：期望状态前置（0 或 1）+ 驳回信息一次写入（CAS） */
    int updateRejected(@Param("id") Long id, @Param("expectedStatus") Integer expectedStatus,
                       @Param("rejectBy") Long rejectBy, @Param("rejectReason") String rejectReason);

    /** 标记入伍：2→3（CAS：WHERE status=2） */
    int updateEnlisted(@Param("id") Long id);
}
