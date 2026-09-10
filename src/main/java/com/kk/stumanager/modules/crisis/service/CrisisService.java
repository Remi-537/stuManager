package com.kk.stumanager.modules.crisis.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.crisis.dto.CrisisActionCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisFinishCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentQuery;
import com.kk.stumanager.modules.crisis.dto.CrisisSummaryCreate;
import com.kk.stumanager.modules.crisis.vo.CrisisActionVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentDetailVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisStatsVO;

import java.util.List;

/**
 * 危机处理业务接口（第 26 课 · 事件类模块）。
 *
 * 【本课两大亮点】
 *   ① 上报即存 + 分级即时通知：危机事件没有"草稿"，上报即落库并生成业务编号；
 *      等级 ≥ 重大时自动站内通知书记/管理员（跨模块调 SysMessageService）；
 *   ② 处置时间线：crisis_action 只增不改，按时间正序构成可追溯的处置过程。
 *
 * 角色分工（架构文档 8.2）：admin 全量；dean 本院全流程；secretary 本院处置线（不含上报）；
 * counselor 本班上报+处置；**学生无权限（不可见）**。
 */
public interface CrisisService {

    /** 事件分页（数据范围：dean/书记本院、辅导员本班、其他角色不可见） */
    PageResult<CrisisIncidentVO> incidentPage(CrisisIncidentQuery query);

    /** 事件详情（含处置时间线 + 总结复盘） */
    CrisisIncidentDetailVO incidentDetail(Long id);

    /** 上报事件（★上报即存：自动编号 + 重大事件即时通知），返回事件 ID */
    Long incidentReport(CrisisIncidentCreate dto);

    /** 添加处置记录（待处置 → 处置中 自动流转），返回记录 ID */
    Long actionAdd(CrisisActionCreate dto);

    /** 标记已处置（处置中 → 已处置，写处置结论） */
    void incidentFinish(Long id, CrisisFinishCreate dto);

    /** 提交总结复盘（已处置 → 已复盘；同一事件重复提交=覆盖），返回总结 ID */
    Long summarySubmit(CrisisSummaryCreate dto);

    /** 处置时间线（某事件的全部处置记录，按时间正序） */
    List<CrisisActionVO> actionTimeline(Long incidentId);

    /** 分级分类统计（总数 + 按类型/等级/学院三个维度） */
    CrisisStatsVO stats(CrisisIncidentQuery query);
}
