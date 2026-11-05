package com.kk.stumanager.modules.crisis.mapper;

import com.kk.stumanager.modules.crisis.entity.CrisisAction;
import com.kk.stumanager.modules.crisis.vo.CrisisActionVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 处置过程数据访问层（手写 SQL）。SQL 在 resources/mapper/crisis/CrisisActionMapper.xml。
 *
 * 【维护约束】只有 insert + 查询两个方法——处置过程 append-only，
 * 与 award_review 同款：**接口没有 update/delete，审计约束靠 API 形状落地**。
 */
@Mapper
public interface CrisisActionMapper {

    /** 落一条处置记录 */
    int insert(CrisisAction action);

    /** 某事件的时间线（按处置时间正序，JOIN 带出执行人姓名） */
    List<CrisisActionVO> findByIncidentId(Long incidentId);

    /** 某事件的处置记录条数 */
    long countByIncidentId(Long incidentId);
}
