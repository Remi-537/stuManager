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

    /** 分页查询（带已申请人数子查询） */
    List<AwardItemVO> findByQuery(AwardItemQuery query);

    long findCountByQuery(AwardItemQuery query);

    /** 状态流转：只改 status */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /** 逻辑删除 */
    int softDelete(Long id);
}
