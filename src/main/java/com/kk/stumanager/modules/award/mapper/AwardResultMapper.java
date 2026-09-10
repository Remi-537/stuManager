package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.dto.AwardResultQuery;
import com.kk.stumanager.modules.award.entity.AwardResult;
import com.kk.stumanager.modules.award.vo.AwardResultVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 获奖结果数据访问层（手写 SQL）。SQL 在 resources/mapper/award/AwardResultMapper.xml。
 *
 * 【知识点：方案级批量推进】
 *   公示/发文是"整个奖项一起动"的动作，所以用 updateStatusByItem 一条 UPDATE 搞定；
 *   写公示期/发文号这类带附加字段的推进，另给 updatePublicize / updateEffective，
 *   在一条 UPDATE 里同时改状态和业务字段（原子，不会出现"状态变了但日期没写"的中间态）。
 */
@Mapper
public interface AwardResultMapper {

    /** 批量插入获奖名单（定名单时一次性落库） */
    int insertBatch(@Param("list") List<AwardResult> list);

    List<AwardResultVO> findByQuery(AwardResultQuery query);

    long findCountByQuery(AwardResultQuery query);

    /** 某奖项结果行数（判断是否已定名单） */
    long countByItemId(@Param("itemId") Long itemId);

    /** 按奖项清旧结果（重新定名单前清旧——定名单是幂等的"全量重定"） */
    int deleteByItemId(@Param("itemId") Long itemId);

    /** 状态推进（不带附加字段的通用推进） */
    int updateStatusByItem(@Param("itemId") Long itemId,
                           @Param("fromStatus") Integer fromStatus,
                           @Param("toStatus") Integer toStatus);

    /** 开始公示：0→1 同时写公示起止日期 */
    int updatePublicize(@Param("itemId") Long itemId,
                        @Param("publicizeStart") LocalDate publicizeStart,
                        @Param("publicizeEnd") LocalDate publicizeEnd);

    /** 发文生效：1→2 同时写发文号 */
    int updateEffective(@Param("itemId") Long itemId,
                        @Param("docNo") String docNo);
}
