package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.entity.AwardItem;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 奖项数据访问层（手写 SQL）。SQL 在 resources/mapper/award/AwardItemMapper.xml。
 *
 * 【知识点：状态流转只给专用方法】
 *   updateStatus 只改 status（合法转移由 Service 用 AwardItemStatus 状态机校验），
 *   不给"全字段 update 顺带改状态"的口子——**通道收窄，越权就无从发生**。
 */
@Mapper
public interface AwardItemMapper {

    /** 新建奖项（自增主键回填 id） */
    int insert(AwardItem item);

    /** 编辑奖项（仅草稿态允许；状态字段不在本方法内） */
    int update(AwardItem item);

    /** 按主键查询（未删除） */
    AwardItem findById(Long id);

    /**
     * 按主键查询并加行锁（SELECT ... FOR UPDATE；未删除）。
     *
     * 【第 47 课 H-03】定名单前先锁获奖项行：并发"定名单"在此串行化，
     * 避免两条线程都基于同一读取态各算一份名单、重复落 award_result。
     */
    AwardItem findByIdForUpdate(Long id);

    /** 分页查询（带已申请人数子查询） */
    List<AwardItemVO> findByQuery(AwardItemQuery query);

    long findCountByQuery(AwardItemQuery query);

    /** 状态流转：只改 status（无前置，仅历史调用；新增流转一律走 updateStatusIf） */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 状态流转 CAS：带"读取时的状态"做前置条件。
     *
     * @return 影响行数；0 = 该奖项已被并发处理，Service 抛 400 回滚
     */
    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /** 逻辑删除 */
    int softDelete(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<AwardItem> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}