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

    /** 按主键查询（未删除） */
    EnlistRecord findById(Long id);

    /** 某学生某年在途记录（状态非驳回；查重用），不存在返回 null */
    EnlistRecord findActiveByStudentAndYear(@Param("studentId") Long studentId, @Param("applyYear") String applyYear);

    /** 管理列表（数据范围条件由 Service 填充） */
    List<EnlistRecordVO> findByQuery(EnlistRecordQuery query);

    /** 管理列表计数（与列表共用 scope 片段） */
    long findCountByQuery(EnlistRecordQuery query);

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