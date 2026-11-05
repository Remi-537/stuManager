package com.kk.stumanager.modules.crisis.mapper;

import com.kk.stumanager.modules.crisis.entity.CrisisSummary;
import com.kk.stumanager.modules.crisis.vo.CrisisSummaryVO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 处置总结数据访问层（手写 SQL）。SQL 在 resources/mapper/crisis/CrisisSummaryMapper.xml。
 *
 * 【设计说明：一对一关系用"查-改-插"实现 upsert】
 * 唯一键 uk_incident 保证一个事件只有一份总结；Service 先 findByIncidentId 判断走 update 还是 insert。
 * 与 assess_record 的三段式同款，只是这里判重靠"业务唯一"而不是"业务组合键"。
 */
@Mapper
public interface CrisisSummaryMapper {

    int insert(CrisisSummary summary);

    /** 覆盖式更新（同一事件重新复盘时整篇覆盖） */
    int update(CrisisSummary summary);

    /** 详情展示用（JOIN 带出总结人姓名） */
    CrisisSummaryVO findByIncidentId(Long incidentId);

    /** 判断走 update 还是 insert 用（纯实体，不带 JOIN） */
    CrisisSummary findEntityByIncidentId(Long incidentId);
}
