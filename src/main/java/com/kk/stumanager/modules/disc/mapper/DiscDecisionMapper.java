package com.kk.stumanager.modules.disc.mapper;

import com.kk.stumanager.modules.disc.entity.DiscDecision;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 处分决定数据访问层（手写 SQL）。SQL 在 resources/mapper/disc/DiscDecisionMapper.xml。
 *
 * 【知识点】决定表只提供 insert + 查 + 改状态——没有 update 全字段、没有 delete：
 *   处分决定是审计数据，"改"和"删"都是禁区；状态流转走专用的 updateStatus，
 *   且流转合法性由 Service 用 DiscStatus 状态机校验（Mapper 永远不做业务判断）。
 */
@Mapper
public interface DiscDecisionMapper {

    /** 落一条处分决定（初始状态=决定中） */
    int insert(DiscDecision decision);

    /** 按主键查询 */
    DiscDecision findById(Long id);

    /** 某事件下的决定（一事件一决定约定；将来多决定时改列表） */
    DiscDecision findByCaseId(Long caseId);

    /** 第 44 课：某事件的最新一条决定（详情弹窗用；脏数据多条时不抛 TooManyResults） */
    DiscDecision findLatestByCaseId(Long caseId);

    /** 状态流转：只改 status（合法转移由 Service 校验） */
    int updateStatus(Long id, Integer status);

    /**
     * 状态流转 CAS（第 36 课）：只有当前状态等于 fromStatus 才生效。
     *
     * @return 影响行数；0 = 已被并发处理
     */
    int updateStatusIf(Long id, Integer fromStatus, Integer toStatus);

    /** 期满且未提醒的已生效决定（decision_date + valid_period 月 <= 截止日） */
    List<DiscDecision> findExpiredEffective(@Param("deadline") LocalDate deadline);

    /** 抢占"已提醒"标记（CAS：仅 expire_notified=0 时置 1）；返回 1 = 抢到，0 = 已被处理 */
    int updateExpireNotified(Long id);

    /** 某学生"未解除且已生效"的处分数量（仅统计 status=1 已生效；跨模块评奖资格校验用） */
    long countActiveByStudent(@Param("studentId") Long studentId);
}
