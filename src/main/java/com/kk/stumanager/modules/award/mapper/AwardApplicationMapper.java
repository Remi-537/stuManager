package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 申请/推荐数据访问层（手写 SQL）。SQL 在 resources/mapper/award/AwardApplicationMapper.xml。
 *
 * 【知识点：定名单为什么要"按 ids 批量改 + 按状态批量改"两条路】
 *   获奖者是一组具体 id（候选池里排序取前 N）→ updateStatusByIds；
 *   落选者是"该项目下所有还是候选态的申请"→ updateStatusByItemAndStatus。
 *   两条 UPDATE 就能定完名单，避免逐行 update 的 N 次往返。
 *   注意调用顺序：**先改获奖者，再按剩余状态改落选者**，否则会把获奖者一起打成未获奖。
 */
@Mapper
public interface AwardApplicationMapper {

    int insert(AwardApplication application);

    AwardApplication findById(Long id);

    /** 同一奖项+同一学生是否已申请（重复申请的第一道拦截） */
    AwardApplication findByItemAndStudent(@Param("itemId") Long itemId,
                                          @Param("studentId") Long studentId);

    List<AwardApplicationVO> findByQuery(AwardApplicationQuery query);

    long findCountByQuery(AwardApplicationQuery query);

    /** 状态流转：只改 status */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 审核状态 CAS：带"读取时的状态"作为前置条件（第 36 课）。
     *
     * @return 影响行数；0 = 已被并发审核（同一级被审两次会插两条 award_review 并互相覆盖结论）
     */
    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /** 某奖项下指定状态的申请（定名单时候选池：status=3 复审通过） */
    List<AwardApplication> findByItemAndStatus(@Param("itemId") Long itemId,
                                               @Param("status") Integer status);

    /**
     * 批量改状态（获奖者：候选池排序取前 N 后一次性置"已获奖"）。
     *
     * 【第 47 课 H-04】带 fromStatus 前置：并发场景下已被别人改走状态的申请不会被再次覆盖；
     * 影响行数应等于 ids.size()，不符由 Service 抛 400 回滚。
     */
    int updateStatusByIds(@Param("ids") List<Long> ids,
                          @Param("fromStatus") Integer fromStatus,
                          @Param("toStatus") Integer toStatus);

    /** 按奖项+状态批量改（落选者：定完获奖者后，剩余候选态整体置"未获奖"） */
    int updateStatusByItemAndStatus(@Param("itemId") Long itemId,
                                    @Param("fromStatus") Integer fromStatus,
                                    @Param("toStatus") Integer toStatus);

    /** 某奖项下申请总数（删除奖项前的引用保护） */
    long countByItemId(@Param("itemId") Long itemId);
}
