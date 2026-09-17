package com.kk.stumanager.modules.aid.mapper;

import com.kk.stumanager.modules.aid.dto.AidFundItemQuery;
import com.kk.stumanager.modules.aid.entity.AidFundItem;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 资助项目数据访问层（手写 SQL）。SQL 在 resources/mapper/aid/AidFundItemMapper.xml。
 * 项目表有"编辑全字段"的 update（项目信息可改，与审计表不同）；
 * 状态推进用专用 updateStatus（合法转移由 Service 用 AidFundStatus 校验）。
 */
@Mapper
public interface AidFundItemMapper {

    int insert(AidFundItem item);

    List<AidFundItem> findByQuery(AidFundItemQuery query);

    long findCountByQuery(AidFundItemQuery query);

    AidFundItem findById(Long id);

    AidFundItem findByIdAny(Long id);

    /**
     * 加行锁读取项目（SELECT ... FOR UPDATE，第 36 课）。
     *
     * 名额并发用：审定"通过"前先锁住项目行，把"数名额 + 推状态"串行化——
     * 否则两个并发审定都读到 approved &lt; quota，双双通过就超发了。
     * 必须在事务内调用（@Transactional），锁在事务提交/回滚时释放。
     */
    AidFundItem findByIdForUpdate(Long id);

    int update(AidFundItem item);

    int updateStatus(Long id, Integer status);

    int softDeleteById(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<AidFundItem> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}